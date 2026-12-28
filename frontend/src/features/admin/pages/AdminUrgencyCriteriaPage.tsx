import { useEffect, useMemo, useState } from 'react';

import {
  createUrgencyCriterion,
  listUrgencyCriteria,
  updateUrgencyCriterion,
  type CreateUrgencyCriterionRequest,
  type UrgencyCriterion,
  type UpdateUrgencyCriterionRequest,
} from '@/features/admin/api/adminUrgencyCriteriaApi';
import { ApiError } from '@/shared/api/types';
import {
  FilterableDataTable,
  type FilterableColumn,
} from '@/shared/components/FilterableDataTable';
import {
  AppAlert,
  AppButton,
  AppCheckbox,
  AppChip,
  AppPageHeader,
  AppSectionCard,
  AppConfirmDialog,
  AppTextField,
} from '@/shared/components/app';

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
  const [pendingDeactivate, setPendingDeactivate] = useState<UrgencyCriterion | null>(null);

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

  async function applyActive(item: UrgencyCriterion, active: boolean) {
    setRowBusyCode(item.code);
    setRowError(null);
    try {
      await updateUrgencyCriterion(item.code, { active });
      setPendingDeactivate(null);
      await loadCriteria();
    } catch (err) {
      setRowError(extractApiError(err));
    } finally {
      setRowBusyCode(null);
    }
  }

  async function toggleActive(item: UrgencyCriterion) {
    if (item.active) {
      setPendingDeactivate(item);
      return;
    }
    await applyActive(item, true);
  }

  const isEditing = editingCode !== null;

  const criteriaColumns = useMemo((): FilterableColumn<UrgencyCriterion>[] => {
    return [
      {
        id: 'code',
        label: 'Mã',
        minWidth: 'min-w-[140px]',
        cellClassName: 'font-mono text-xs',
        render: (item) => item.code,
      },
      {
        id: 'label',
        label: 'Nhãn',
        minWidth: 'min-w-[180px]',
        render: (item) => item.label,
      },
      {
        id: 'question',
        label: 'Câu hỏi (citizen)',
        minWidth: 'min-w-[260px]',
        cellClassName: 'max-w-xs text-muted-foreground',
        render: (item) => (
          <span title={item.questionText}>{truncateText(item.questionText)}</span>
        ),
      },
      {
        id: 'weight',
        label: 'Trọng số',
        minWidth: 'min-w-[90px]',
        render: (item) => item.weight,
      },
      {
        id: 'sortOrder',
        label: 'Thứ tự',
        minWidth: 'min-w-[90px]',
        render: (item) => item.sortOrder,
      },
      {
        id: 'status',
        label: 'Trạng thái',
        minWidth: 'min-w-[120px]',
        render: (item) => (
          <AppChip
            label={item.active ? 'Hoạt động' : 'Ngừng'}
            color={item.active ? 'success' : 'default'}
            variant={item.active ? 'filled' : 'outlined'}
          />
        ),
      },
      {
        id: 'actions',
        label: 'Thao tác',
        minWidth: 'min-w-[180px]',
        render: (item) => (
          <div className="flex flex-wrap gap-2">
            <AppButton type="button" variant="outlined" onClick={() => startEdit(item)}>
              Sửa
            </AppButton>
            <AppButton
              type="button"
              variant="outlined"
              disabled={rowBusyCode === item.code}
              onClick={() => void toggleActive(item)}
            >
              {item.active ? 'Ngừng' : 'Kích hoạt'}
            </AppButton>
          </div>
        ),
      },
    ];
  }, [rowBusyCode]);

  return (
    <div className="mx-auto max-w-6xl space-y-6 px-4 py-8">
      <AppPageHeader
        title="Tiêu chí nguy cấp"
        subtitle="Quản lý câu hỏi và trọng số chấm điểm nguy cấp cho công dân."
      />

      <AppSectionCard
        title={isEditing ? 'Cập nhật tiêu chí' : 'Thêm tiêu chí mới'}
        description={
          isEditing
            ? 'Mã tiêu chí không thể thay đổi sau khi tạo.'
            : 'Mã dùng chữ in hoa và dấu gạch dưới, ví dụ NEAR_SCHOOL.'
        }
      >
        <form className="space-y-4" onSubmit={handleSubmit}>
          {formError ? <AppAlert severity="error">{formError}</AppAlert> : null}

          <div className="grid gap-4 sm:grid-cols-2">
            <AppTextField
              id="code"
              label="Mã"
              value={form.code}
              onChange={(event) =>
                setForm((prev) => ({ ...prev, code: event.target.value }))
              }
              disabled={isEditing}
              required
              placeholder="HAS_WEAPON"
            />
            <AppTextField
              id="label"
              label="Nhãn (admin)"
              value={form.label}
              onChange={(event) =>
                setForm((prev) => ({ ...prev, label: event.target.value }))
              }
              helperText="Nhãn = quản trị nội bộ; không hiển thị cho công dân."
              required
            />
            <AppTextField
              id="questionText"
              label="Câu hỏi (công dân)"
              value={form.questionText}
              onChange={(event) =>
                setForm((prev) => ({ ...prev, questionText: event.target.value }))
              }
              helperText={
                isEditing && editingCode && DEFAULT_SEEDED_CODES.has(editingCode)
                  ? 'Tiêu chí mặc định — chỉnh câu hỏi sẽ cập nhật wizard ngay.'
                  : 'Câu hỏi = hiển thị cho công dân trong biểu mẫu báo cáo.'
              }
              required
              sx={{ gridColumn: { sm: 'span 2' } }}
            />
            <AppTextField
              id="weight"
              label="Trọng số (0–100)"
              type="number"
              slotProps={{ htmlInput: { min: 0, max: 100 } }}
              value={form.weight}
              onChange={(event) =>
                setForm((prev) => ({ ...prev, weight: event.target.value }))
              }
              required
            />
            <AppTextField
              id="sortOrder"
              label="Thứ tự hiển thị"
              type="number"
              slotProps={{ htmlInput: { min: 0 } }}
              value={form.sortOrder}
              onChange={(event) =>
                setForm((prev) => ({ ...prev, sortOrder: event.target.value }))
              }
              required
            />
          </div>

          <AppCheckbox
            checked={form.active}
            onChange={(checked) => setForm((prev) => ({ ...prev, active: checked }))}
            label="Đang hoạt động"
          />

          <div className="flex gap-3">
            <AppButton type="submit" loading={submitting}>
              {isEditing ? 'Lưu thay đổi' : 'Tạo tiêu chí'}
            </AppButton>
            {isEditing ? (
              <AppButton type="button" variant="outlined" onClick={resetForm}>
                Hủy
              </AppButton>
            ) : null}
          </div>
        </form>
      </AppSectionCard>

      <AppSectionCard title="Danh sách tiêu chí">
        {rowError ? <AppAlert severity="error">{rowError}</AppAlert> : null}
        <FilterableDataTable
          columns={criteriaColumns}
          data={criteria}
          rowKey={(item) => item.code}
          loading={loading}
          error={loadError}
          onRetry={() => void loadCriteria()}
          retryLabel="Thử lại"
          emptyMessage="Chưa có tiêu chí nào."
          filteredEmptyMessage="Không có tiêu chí phù hợp."
          hasUnfilteredData={criteria.length > 0}
          minTableWidth="min-w-[1180px]"
          className={rowError ? 'mt-4' : undefined}
        />
      </AppSectionCard>
      <AppConfirmDialog
        open={pendingDeactivate !== null}
        onClose={() => {
          if (!rowBusyCode) {
            setPendingDeactivate(null);
          }
        }}
        onConfirm={() => {
          if (pendingDeactivate) {
            void applyActive(pendingDeactivate, false);
          }
        }}
        title={`Ngừng tiêu chí "${pendingDeactivate?.label ?? ''}"?`}
        description="Câu hỏi sẽ không hiển thị trong biểu mẫu báo cáo."
        confirmLabel="Ngừng"
        confirmColor="error"
        confirming={rowBusyCode !== null}
      />
    </div>
  );
}
