import { useEffect, useState } from 'react';

import {
  createUrgencyCriterion,
  listUrgencyCriteria,
  updateUrgencyCriterion,
  type CreateUrgencyCriterionRequest,
  type UrgencyCriterion,
  type UpdateUrgencyCriterionRequest,
} from '@/features/admin/api/adminUrgencyCriteriaApi';
import { ApiError } from '@/shared/api/types';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { cn } from '@/lib/utils';

type FormState = {
  code: string;
  label: string;
  questionText: string;
  weight: string;
  sortOrder: string;
  active: boolean;
};

const EMPTY_FORM: FormState = {
  code: '',
  label: '',
  questionText: '',
  weight: '0',
  sortOrder: '0',
  active: true,
};

const DEFAULT_SEEDED_CODES = new Set([
  'HAS_WEAPON',
  'IS_HAPPENING_NOW',
  'HAS_INJURED_PEOPLE',
]);

function truncateText(text: string, maxLength = 48): string {
  if (text.length <= maxLength) {
    return text;
  }
  return `${text.slice(0, maxLength - 1)}…`;
}

function extractApiError(err: unknown): string {
  if (err instanceof ApiError) {
    return err.status === 403
      ? 'Bạn không có quyền quản lý tiêu chí nguy cấp.'
      : (err.problem.detail ?? err.message);
  }
  return 'Đã xảy ra lỗi không mong muốn.';
}

export function AdminUrgencyCriteriaPage() {
  const [criteria, setCriteria] = useState<UrgencyCriterion[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [form, setForm] = useState<FormState>(EMPTY_FORM);
  const [editingCode, setEditingCode] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [rowBusyCode, setRowBusyCode] = useState<string | null>(null);
  const [rowError, setRowError] = useState<string | null>(null);

  async function loadCriteria() {
    setLoading(true);
    setLoadError(null);
    try {
      const items = await listUrgencyCriteria();
      setCriteria(items);
    } catch (err) {
      setLoadError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void loadCriteria();
  }, []);

  function resetForm() {
    setForm(EMPTY_FORM);
    setEditingCode(null);
    setFormError(null);
  }

  function startEdit(item: UrgencyCriterion) {
    setEditingCode(item.code);
    setForm({
      code: item.code,
      label: item.label,
      questionText: item.questionText,
      weight: String(item.weight),
      sortOrder: String(item.sortOrder),
      active: item.active,
    });
    setFormError(null);
  }

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setFormError(null);
    try {
      const weight = Number(form.weight);
      const sortOrder = Number(form.sortOrder);
      if (editingCode) {
        const body: UpdateUrgencyCriterionRequest = {
          label: form.label.trim(),
          questionText: form.questionText.trim(),
          weight,
          sortOrder,
          active: form.active,
        };
        await updateUrgencyCriterion(editingCode, body);
      } else {
        const body: CreateUrgencyCriterionRequest = {
          code: form.code.trim(),
          label: form.label.trim(),
          questionText: form.questionText.trim(),
          weight,
          sortOrder,
          active: form.active,
        };
        await createUrgencyCriterion(body);
      }
      resetForm();
      await loadCriteria();
    } catch (err) {
      setFormError(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  }

  async function toggleActive(item: UrgencyCriterion) {
    if (item.active) {
      const confirmed = window.confirm(
        `Ngừng tiêu chí "${item.label}"? Câu hỏi sẽ không hiển thị trong biểu mẫu báo cáo.`,
      );
      if (!confirmed) {
        return;
      }
    }
    setRowBusyCode(item.code);
    setRowError(null);
    try {
      await updateUrgencyCriterion(item.code, { active: !item.active });
      await loadCriteria();
    } catch (err) {
      setRowError(extractApiError(err));
    } finally {
      setRowBusyCode(null);
    }
  }

  const isEditing = editingCode !== null;

  return (
    <div className="mx-auto max-w-5xl space-y-6 px-4 py-8">
      <div>
        <h1 className="text-2xl font-semibold text-primary">Tiêu chí nguy cấp</h1>
        <p className="mt-1 text-muted-foreground">
          Quản lý câu hỏi và trọng số chấm điểm nguy cấp cho công dân.
        </p>
      </div>

      <Card>
        <CardHeader>
          <CardTitle className="text-xl">
            {isEditing ? 'Cập nhật tiêu chí' : 'Thêm tiêu chí mới'}
          </CardTitle>
          <CardDescription>
            {isEditing
              ? 'Mã tiêu chí không thể thay đổi sau khi tạo.'
              : 'Mã dùng chữ in hoa và dấu gạch dưới, ví dụ NEAR_SCHOOL.'}
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form className="space-y-4" onSubmit={handleSubmit}>
            {formError && (
              <Alert variant="destructive">
                <AlertDescription>{formError}</AlertDescription>
              </Alert>
            )}

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="code">Mã</Label>
                <Input
                  id="code"
                  value={form.code}
                  onChange={(e) =>
                    setForm((prev) => ({ ...prev, code: e.target.value }))
                  }
                  disabled={isEditing}
                  required
                  placeholder="HAS_WEAPON"
                />
              </div>
              <div className="space-y-2">
                <Label htmlFor="label">Nhãn (admin)</Label>
                <Input
                  id="label"
                  value={form.label}
                  onChange={(e) =>
                    setForm((prev) => ({ ...prev, label: e.target.value }))
                  }
                  required
                />
                <p className="text-xs text-muted-foreground">
                  Nhãn = quản trị nội bộ; không hiển thị cho công dân.
                </p>
              </div>
              <div className="space-y-2 sm:col-span-2">
                <Label htmlFor="questionText">Câu hỏi (công dân)</Label>
                <Input
                  id="questionText"
                  value={form.questionText}
                  onChange={(e) =>
                    setForm((prev) => ({
                      ...prev,
                      questionText: e.target.value,
                    }))
                  }
                  required
                />
                <p className="text-xs text-muted-foreground">
                  Câu hỏi = hiển thị cho công dân trong biểu mẫu báo cáo.
                </p>
                {isEditing && DEFAULT_SEEDED_CODES.has(editingCode) && (
                  <p className="text-xs text-muted-foreground">
                    Tiêu chí mặc định — chỉnh câu hỏi sẽ cập nhật wizard ngay.
                  </p>
                )}
              </div>
              <div className="space-y-2">
                <Label htmlFor="weight">Trọng số (0–100)</Label>
                <Input
                  id="weight"
                  type="number"
                  min={0}
                  max={100}
                  value={form.weight}
                  onChange={(e) =>
                    setForm((prev) => ({ ...prev, weight: e.target.value }))
                  }
                  required
                />
              </div>
              <div className="space-y-2">
                <Label htmlFor="sortOrder">Thứ tự hiển thị</Label>
                <Input
                  id="sortOrder"
                  type="number"
                  min={0}
                  value={form.sortOrder}
                  onChange={(e) =>
                    setForm((prev) => ({ ...prev, sortOrder: e.target.value }))
                  }
                  required
                />
              </div>
            </div>

            <div className="flex items-center gap-2">
              <input
                id="active"
                type="checkbox"
                className="h-5 w-5 rounded border-input"
                checked={form.active}
                onChange={(e) =>
                  setForm((prev) => ({ ...prev, active: e.target.checked }))
                }
              />
              <Label htmlFor="active" className="text-base">
                Đang hoạt động
              </Label>
            </div>

            <div className="flex gap-3">
              <Button type="submit" disabled={submitting}>
                {submitting
                  ? 'Đang lưu…'
                  : isEditing
                    ? 'Lưu thay đổi'
                    : 'Tạo tiêu chí'}
              </Button>
              {isEditing && (
                <Button type="button" variant="outline" onClick={resetForm}>
                  Hủy
                </Button>
              )}
            </div>
          </form>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle className="text-xl">Danh sách tiêu chí</CardTitle>
        </CardHeader>
        <CardContent>
          {loading && (
            <p className="text-muted-foreground">Đang tải danh sách…</p>
          )}
          {!loading && loadError && (
            <div className="space-y-3">
              <Alert variant="destructive">
                <AlertDescription>{loadError}</AlertDescription>
              </Alert>
              <Button variant="outline" onClick={() => void loadCriteria()}>
                Thử lại
              </Button>
            </div>
          )}
          {!loading && !loadError && (
            <>
              {rowError && (
                <Alert variant="destructive" className="mb-4">
                  <AlertDescription>{rowError}</AlertDescription>
                </Alert>
              )}
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="border-b text-left text-muted-foreground">
                      <th className="pb-2 pr-4">Mã</th>
                      <th className="pb-2 pr-4">Nhãn</th>
                      <th className="pb-2 pr-4">Câu hỏi (citizen)</th>
                      <th className="pb-2 pr-4">Trọng số</th>
                      <th className="pb-2 pr-4">Thứ tự</th>
                      <th className="pb-2 pr-4">Trạng thái</th>
                      <th className="pb-2">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody>
                    {criteria.map((item) => (
                      <tr key={item.code} className="border-b last:border-0">
                        <td className="py-3 pr-4 font-mono text-xs">
                          {item.code}
                        </td>
                        <td className="py-3 pr-4">{item.label}</td>
                        <td
                          className="py-3 pr-4 max-w-xs text-muted-foreground"
                          title={item.questionText}
                        >
                          {truncateText(item.questionText)}
                        </td>
                        <td className="py-3 pr-4">{item.weight}</td>
                        <td className="py-3 pr-4">{item.sortOrder}</td>
                        <td className="py-3 pr-4">
                          <span
                            className={cn(
                              'rounded px-2 py-0.5 text-xs',
                              item.active
                                ? 'bg-green-100 text-green-800'
                                : 'bg-muted text-muted-foreground',
                            )}
                          >
                            {item.active ? 'Hoạt động' : 'Ngừng'}
                          </span>
                        </td>
                        <td className="py-3">
                          <div className="flex flex-wrap gap-2">
                            <Button
                              type="button"
                              variant="outline"
                              size="sm"
                              onClick={() => startEdit(item)}
                            >
                              Sửa
                            </Button>
                            <Button
                              type="button"
                              variant="outline"
                              size="sm"
                              disabled={rowBusyCode === item.code}
                              onClick={() => void toggleActive(item)}
                            >
                              {item.active ? 'Ngừng' : 'Kích hoạt'}
                            </Button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
