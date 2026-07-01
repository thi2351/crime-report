import { useEffect, useRef, useState } from 'react';

import {
  createCategory,
  listCategories,
  updateCategory,
  URGENCY_LEVELS,
  type AdminCategory,
  type CreateCategoryRequest,
  type UpdateCategoryRequest,
  type UrgencyLevel,
} from '@/features/admin/api/adminCategoryApi';
import { listUrgencyCriteria, type UrgencyCriterion } from '@/features/admin/api/adminUrgencyCriteriaApi';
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
  name: string;
  description: string;
  defaultUrgencyLevel: UrgencyLevel;
  baseUrgencyScore: string;
  defaultDepartmentType: string;
  active: boolean;
  enabledCriterionCodes: string[];
};

type FieldErrors = Record<string, string>;

function defaultEnabledCodes(criteria: UrgencyCriterion[]): string[] {
  return criteria.filter((c) => c.active).map((c) => c.code);
}

const EMPTY_FORM = (criteria: UrgencyCriterion[]): FormState => ({
  code: '',
  name: '',
  description: '',
  defaultUrgencyLevel: 'MEDIUM',
  baseUrgencyScore: '',
  defaultDepartmentType: 'POLICE',
  active: true,
  enabledCriterionCodes: defaultEnabledCodes(criteria),
});

const FIELD_ERROR_CODE_MESSAGES: Record<string, string> = {
  duplicate: 'Mã danh mục đã tồn tại',
  invalid: 'Giá trị không hợp lệ',
};

function extractApiError(err: unknown): {
  detail: string;
  fieldErrors: FieldErrors;
} {
  if (err instanceof ApiError) {
    const fieldErrors: FieldErrors = {};
    for (const item of err.problem.errors ?? []) {
      if (item.field) {
        fieldErrors[item.field] =
          item.message ??
          (item.code ? FIELD_ERROR_CODE_MESSAGES[item.code] : undefined) ??
          'Không hợp lệ';
      }
    }
    const detail =
      err.status === 403
        ? 'Bạn không có quyền quản lý danh mục.'
        : (err.problem.detail ?? err.message);
    return { detail, fieldErrors };
  }
  return { detail: 'Đã xảy ra lỗi không mong muốn.', fieldErrors: {} };
}

export function AdminCategoriesPage() {
  const [categories, setCategories] = useState<AdminCategory[]>([]);
  const [urgencyCriteria, setUrgencyCriteria] = useState<UrgencyCriterion[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [editingId, setEditingId] = useState<string | null>(null);
  const [form, setForm] = useState<FormState>(() => EMPTY_FORM([]));
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  const [rowBusyId, setRowBusyId] = useState<string | null>(null);
  const [rowError, setRowError] = useState<string | null>(null);
  const loadGenerationRef = useRef(0);

  async function loadPageData() {
    const generation = ++loadGenerationRef.current;
    setLoading(true);
    setLoadError(null);
    try {
      const [data, criteria] = await Promise.all([
        listCategories(),
        listUrgencyCriteria(),
      ]);
      if (generation !== loadGenerationRef.current) {
        return;
      }
      setCategories(data);
      setUrgencyCriteria(criteria);
    } catch (err) {
      if (generation !== loadGenerationRef.current) {
        return;
      }
      setLoadError(extractApiError(err).detail);
    } finally {
      if (generation === loadGenerationRef.current) {
        setLoading(false);
      }
    }
  }

  useEffect(() => {
    void loadPageData();
    return () => {
      loadGenerationRef.current += 1;
    };
  }, []);

  useEffect(() => {
    if (editingId !== null || urgencyCriteria.length === 0) {
      return;
    }
    setForm((prev) => {
      if (prev.enabledCriterionCodes.length > 0) {
        return prev;
      }
      return {
        ...prev,
        enabledCriterionCodes: defaultEnabledCodes(urgencyCriteria),
      };
    });
  }, [urgencyCriteria, editingId]);

  function resetForm() {
    setEditingId(null);
    setForm(EMPTY_FORM(urgencyCriteria));
    setFormError(null);
    setFieldErrors({});
  }

  function startEdit(category: AdminCategory) {
    setEditingId(category.id);
    setForm({
      code: category.code,
      name: category.name,
      description: category.description ?? '',
      defaultUrgencyLevel: category.defaultUrgencyLevel,
      baseUrgencyScore: String(category.baseUrgencyScore),
      defaultDepartmentType: category.defaultDepartmentType,
      active: category.active,
      enabledCriterionCodes: [...category.enabledCriterionCodes],
    });
    setFormError(null);
    setFieldErrors({});
  }

  function toggleCriterionCode(code: string, checked: boolean) {
    setForm((prev) => {
      const next = new Set(prev.enabledCriterionCodes);
      if (checked) {
        next.add(code);
      } else {
        next.delete(code);
      }
      return { ...prev, enabledCriterionCodes: [...next] };
    });
  }

  const activeCriteria = urgencyCriteria.filter((c) => c.active);

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setFormError(null);
    setFieldErrors({});

    const trimmedCode = form.code.trim();
    const trimmedName = form.name.trim();
    const trimmedDescription = form.description.trim();
    const trimmedDepartmentType = form.defaultDepartmentType.trim();
    const parsedBaseScore = form.baseUrgencyScore.trim();
    const baseUrgencyScore =
      parsedBaseScore === '' ? undefined : Number(parsedBaseScore);

    try {
      if (editingId) {
        const body: UpdateCategoryRequest = {
          name: trimmedName,
          description: trimmedDescription ? trimmedDescription : undefined,
          defaultUrgencyLevel: form.defaultUrgencyLevel,
          baseUrgencyScore,
          defaultDepartmentType: trimmedDepartmentType,
          active: form.active,
          enabledCriterionCodes: form.enabledCriterionCodes,
        };
        await updateCategory(editingId, body);
      } else {
        const body: CreateCategoryRequest = {
          code: trimmedCode,
          name: trimmedName,
          description: trimmedDescription ? trimmedDescription : undefined,
          defaultUrgencyLevel: form.defaultUrgencyLevel,
          baseUrgencyScore,
          defaultDepartmentType: trimmedDepartmentType,
          active: form.active,
          enabledCriterionCodes: form.enabledCriterionCodes,
        };
        await createCategory(body);
      }
      resetForm();
      await loadPageData();
    } catch (err) {
      const { detail, fieldErrors: fe } = extractApiError(err);
      setFormError(detail);
      setFieldErrors(fe);
    } finally {
      setSubmitting(false);
    }
  }

  async function toggleActive(category: AdminCategory) {
    const nextActive = !category.active;
    const confirmMessage = nextActive
      ? `Kích hoạt lại danh mục "${category.name}"?`
      : `Vô hiệu hóa danh mục "${category.name}"?`;
    if (!window.confirm(confirmMessage)) {
      return;
    }
    setRowBusyId(category.id);
    setRowError(null);
    try {
      await updateCategory(category.id, { active: nextActive });
      await loadPageData();
    } catch (err) {
      setRowError(extractApiError(err).detail);
    } finally {
      setRowBusyId(null);
    }
  }

  const isEditing = editingId !== null;

  return (
      <div className="mx-auto max-w-5xl space-y-6 px-4 py-8">
        <div>
          <h1 className="text-2xl font-semibold text-primary">
            Quản lý danh mục
          </h1>
          <p className="mt-1 text-muted-foreground">
            Tạo và cập nhật danh mục tố giác phục vụ tiếp nhận hồ sơ.
          </p>
        </div>

        <Card>
          <CardHeader>
            <CardTitle className="text-xl">
              {isEditing ? 'Cập nhật danh mục' : 'Thêm danh mục mới'}
            </CardTitle>
            <CardDescription>
              {isEditing
                ? 'Mã danh mục không thể thay đổi sau khi tạo.'
                : 'Điền thông tin để tạo danh mục mới.'}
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
                  />
                  {fieldErrors.code && (
                    <p className="text-sm text-destructive">
                      {fieldErrors.code}
                    </p>
                  )}
                </div>

                <div className="space-y-2">
                  <Label htmlFor="name">Tên</Label>
                  <Input
                    id="name"
                    value={form.name}
                    onChange={(e) =>
                      setForm((prev) => ({ ...prev, name: e.target.value }))
                    }
                    required
                  />
                  {fieldErrors.name && (
                    <p className="text-sm text-destructive">
                      {fieldErrors.name}
                    </p>
                  )}
                </div>

                <div className="space-y-2">
                  <Label htmlFor="defaultUrgencyLevel">Mức độ khẩn cấp</Label>
                  <select
                    id="defaultUrgencyLevel"
                    className="flex h-12 w-full rounded-md border border-input bg-background px-3 py-2 text-base ring-offset-background focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-50"
                    value={form.defaultUrgencyLevel}
                    onChange={(e) =>
                      setForm((prev) => ({
                        ...prev,
                        defaultUrgencyLevel: e.target.value as UrgencyLevel,
                      }))
                    }
                  >
                    {URGENCY_LEVELS.map((level) => (
                      <option key={level} value={level}>
                        {level}
                      </option>
                    ))}
                  </select>
                  {fieldErrors.defaultUrgencyLevel && (
                    <p className="text-sm text-destructive">
                      {fieldErrors.defaultUrgencyLevel}
                    </p>
                  )}
                </div>

                <div className="space-y-2">
                  <Label htmlFor="baseUrgencyScore">Điểm nền nguy cấp</Label>
                  <Input
                    id="baseUrgencyScore"
                    type="number"
                    min={0}
                    max={100}
                    value={form.baseUrgencyScore}
                    onChange={(e) =>
                      setForm((prev) => ({
                        ...prev,
                        baseUrgencyScore: e.target.value,
                      }))
                    }
                    placeholder="Tự động theo mức độ nếu để trống"
                  />
                  <p className="text-xs text-muted-foreground">
                    Cộng thêm điểm từ câu trả lời người dân (0–100).
                  </p>
                  {fieldErrors.baseUrgencyScore && (
                    <p className="text-sm text-destructive">
                      {fieldErrors.baseUrgencyScore}
                    </p>
                  )}
                </div>

                <div className="space-y-2">
                  <Label htmlFor="defaultDepartmentType">Loại đơn vị</Label>
                  <Input
                    id="defaultDepartmentType"
                    value={form.defaultDepartmentType}
                    onChange={(e) =>
                      setForm((prev) => ({
                        ...prev,
                        defaultDepartmentType: e.target.value,
                      }))
                    }
                    required
                  />
                  {fieldErrors.defaultDepartmentType && (
                    <p className="text-sm text-destructive">
                      {fieldErrors.defaultDepartmentType}
                    </p>
                  )}
                </div>
              </div>

              <div className="space-y-2">
                <Label htmlFor="description">Mô tả</Label>
                <textarea
                  id="description"
                  className="flex min-h-20 w-full rounded-md border border-input bg-background px-3 py-2 text-base ring-offset-background placeholder:text-muted-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-50"
                  value={form.description}
                  onChange={(e) =>
                    setForm((prev) => ({
                      ...prev,
                      description: e.target.value,
                    }))
                  }
                />
                {fieldErrors.description && (
                  <p className="text-sm text-destructive">
                    {fieldErrors.description}
                  </p>
                )}
              </div>

              <div className="space-y-3">
                <Label>Tiêu chí nguy cấp áp dụng</Label>
                <p className="text-xs text-muted-foreground">
                  Chọn câu hỏi hiển thị cho công dân khi chọn danh mục này.
                </p>
                {activeCriteria.length === 0 ? (
                  <p className="text-sm text-muted-foreground">
                    Chưa có tiêu chí hoạt động. Thêm tại trang Tiêu chí nguy cấp.
                  </p>
                ) : (
                  <div className="space-y-2 rounded-md border border-input p-3">
                    {activeCriteria.map((criterion) => {
                      const checked = form.enabledCriterionCodes.includes(
                        criterion.code,
                      );
                      return (
                        <label
                          key={criterion.code}
                          className="flex cursor-pointer items-start gap-3"
                        >
                          <input
                            type="checkbox"
                            className="mt-1 h-4 w-4 rounded border-input"
                            checked={checked}
                            onChange={(e) =>
                              toggleCriterionCode(
                                criterion.code,
                                e.target.checked,
                              )
                            }
                          />
                          <span className="text-sm">
                            <span className="font-medium">{criterion.label}</span>
                            <span className="mt-0.5 block text-muted-foreground">
                              {criterion.questionText}
                            </span>
                          </span>
                        </label>
                      );
                    })}
                  </div>
                )}
                {fieldErrors.enabledCriterionCodes && (
                  <p className="text-sm text-destructive">
                    {fieldErrors.enabledCriterionCodes}
                  </p>
                )}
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
                      : 'Tạo danh mục'}
                </Button>
                {isEditing && (
                  <Button
                    type="button"
                    variant="outline"
                    onClick={resetForm}
                    disabled={submitting}
                  >
                    Hủy
                  </Button>
                )}
              </div>
            </form>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle className="text-xl">Danh sách danh mục</CardTitle>
            <CardDescription>
              Tất cả danh mục hiện có trong hệ thống.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            {rowError && (
              <Alert variant="destructive">
                <AlertDescription>{rowError}</AlertDescription>
              </Alert>
            )}

            {loading && (
              <p className="text-muted-foreground">Đang tải danh mục…</p>
            )}

            {!loading && loadError && (
              <div className="space-y-3">
                <Alert variant="destructive">
                  <AlertDescription>{loadError}</AlertDescription>
                </Alert>
                <Button variant="outline" onClick={() => void loadPageData()}>
                  Thử lại
                </Button>
              </div>
            )}

            {!loading && !loadError && categories.length === 0 && (
              <p className="text-muted-foreground">Chưa có danh mục nào.</p>
            )}

            {!loading && !loadError && categories.length > 0 && (
              <div className="overflow-x-auto">
                <table className="w-full border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b text-muted-foreground">
                      <th className="px-3 py-2 font-medium">Mã</th>
                      <th className="px-3 py-2 font-medium">Tên</th>
                      <th className="px-3 py-2 font-medium">Mức độ khẩn cấp</th>
                      <th className="px-3 py-2 font-medium">Điểm nền</th>
                      <th className="px-3 py-2 font-medium">Loại đơn vị</th>
                      <th className="px-3 py-2 font-medium">Trạng thái</th>
                      <th className="px-3 py-2 font-medium">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody>
                    {categories.map((category) => (
                      <tr key={category.id} className="border-b">
                        <td className="px-3 py-2 font-mono">{category.code}</td>
                        <td className="px-3 py-2">{category.name}</td>
                        <td className="px-3 py-2">
                          {category.defaultUrgencyLevel}
                        </td>
                        <td className="px-3 py-2">{category.baseUrgencyScore}</td>
                        <td className="px-3 py-2">
                          {category.defaultDepartmentType}
                        </td>
                        <td className="px-3 py-2">
                          <span
                            className={cn(
                              'inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium',
                              category.active
                                ? 'bg-primary/10 text-primary'
                                : 'bg-muted text-muted-foreground',
                            )}
                          >
                            {category.active
                              ? 'Đang hoạt động'
                              : 'Vô hiệu hóa'}
                          </span>
                        </td>
                        <td className="px-3 py-2">
                          <div className="flex gap-2">
                            <Button
                              type="button"
                              variant="outline"
                              size="sm"
                              onClick={() => startEdit(category)}
                            >
                              Sửa
                            </Button>
                            <Button
                              type="button"
                              variant="ghost"
                              size="sm"
                              onClick={() => void toggleActive(category)}
                              disabled={rowBusyId === category.id}
                            >
                              {category.active ? 'Vô hiệu hóa' : 'Kích hoạt'}
                            </Button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </CardContent>
        </Card>
      </div>
  );
}
