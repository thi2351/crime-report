import { useEffect, useMemo, useRef, useState } from 'react';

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
import {
  listUrgencyCriteria,
  type UrgencyCriterion,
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
  AppSelect,
  AppConfirmDialog,
  AppTextField,
  AppTextarea,
} from '@/shared/components/app';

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
  return criteria.filter((criterion) => criterion.active).map((criterion) => criterion.code);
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
  const [pendingToggle, setPendingToggle] = useState<AdminCategory | null>(null);
  const loadGenerationRef = useRef(0);

  async function loadPageData() {
    const generation = ++loadGenerationRef.current;
    setLoading(true);
    setLoadError(null);
    try {
      const [data, criteria] = await Promise.all([listCategories(), listUrgencyCriteria()]);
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

  const activeCriteria = urgencyCriteria.filter((criterion) => criterion.active);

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
    const baseUrgencyScore = parsedBaseScore === '' ? undefined : Number(parsedBaseScore);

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
      const { detail, fieldErrors: nextFieldErrors } = extractApiError(err);
      setFormError(detail);
      setFieldErrors(nextFieldErrors);
    } finally {
      setSubmitting(false);
    }
  }

  function toggleActive(category: AdminCategory) {
    setPendingToggle(category);
  }

  async function confirmToggleActive() {
    if (!pendingToggle) {
      return;
    }
    const category = pendingToggle;
    const nextActive = !category.active;
    setRowBusyId(category.id);
    setRowError(null);
    try {
      await updateCategory(category.id, { active: nextActive });
      setPendingToggle(null);
      await loadPageData();
    } catch (err) {
      setRowError(extractApiError(err).detail);
    } finally {
      setRowBusyId(null);
    }
  }

  const isEditing = editingId !== null;

  const categoryColumns = useMemo((): FilterableColumn<AdminCategory>[] => {
    return [
      {
        id: 'code',
        label: 'Mã',
        minWidth: 'min-w-[120px]',
        cellClassName: 'font-mono text-xs',
        render: (category) => category.code,
      },
      {
        id: 'name',
        label: 'Tên',
        minWidth: 'min-w-[220px]',
        render: (category) => category.name,
      },
      {
        id: 'urgency',
        label: 'Mức độ khẩn cấp',
        minWidth: 'min-w-[160px]',
        render: (category) => category.defaultUrgencyLevel,
      },
      {
        id: 'score',
        label: 'Điểm nền',
        minWidth: 'min-w-[100px]',
        render: (category) => category.baseUrgencyScore,
      },
      {
        id: 'department',
        label: 'Loại đơn vị',
        minWidth: 'min-w-[150px]',
        render: (category) => category.defaultDepartmentType,
      },
      {
        id: 'status',
        label: 'Trạng thái',
        minWidth: 'min-w-[140px]',
        render: (category) => (
          <AppChip
            label={category.active ? 'Đang hoạt động' : 'Vô hiệu hóa'}
            color={category.active ? 'primary' : 'default'}
            variant={category.active ? 'filled' : 'outlined'}
          />
        ),
      },
      {
        id: 'actions',
        label: 'Thao tác',
        minWidth: 'min-w-[180px]',
        render: (category) => (
          <div className="flex gap-2">
            <AppButton type="button" variant="outlined" onClick={() => startEdit(category)}>
              Sửa
            </AppButton>
            <AppButton
              type="button"
              variant="text"
              disabled={rowBusyId === category.id}
              onClick={() => void toggleActive(category)}
            >
              {category.active ? 'Vô hiệu hóa' : 'Kích hoạt'}
            </AppButton>
          </div>
        ),
      },
    ];
  }, [rowBusyId]);

  return (
    <div className="mx-auto max-w-6xl space-y-6 px-4 py-8">
      <AppPageHeader
        title="Quản lý danh mục"
        subtitle="Tạo và cập nhật danh mục tố giác phục vụ tiếp nhận hồ sơ."
      />

      <AppSectionCard
        title={isEditing ? 'Cập nhật danh mục' : 'Thêm danh mục mới'}
        description={
          isEditing
            ? 'Mã danh mục không thể thay đổi sau khi tạo.'
            : 'Điền thông tin để tạo danh mục mới.'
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
              error={Boolean(fieldErrors.code)}
              helperText={fieldErrors.code}
            />

            <AppTextField
              id="name"
              label="Tên"
              value={form.name}
              onChange={(event) =>
                setForm((prev) => ({ ...prev, name: event.target.value }))
              }
              required
              error={Boolean(fieldErrors.name)}
              helperText={fieldErrors.name}
            />

            <AppSelect
              label="Mức độ khẩn cấp"
              value={form.defaultUrgencyLevel}
              onChange={(value) =>
                setForm((prev) => ({
                  ...prev,
                  defaultUrgencyLevel: value as UrgencyLevel,
                }))
              }
              options={URGENCY_LEVELS.map((level) => ({ value: level, label: level }))}
              errorText={fieldErrors.defaultUrgencyLevel}
            />

            <AppTextField
              id="baseUrgencyScore"
              label="Điểm nền nguy cấp"
              type="number"
              slotProps={{ htmlInput: { min: 0, max: 100 } }}
              value={form.baseUrgencyScore}
              onChange={(event) =>
                setForm((prev) => ({ ...prev, baseUrgencyScore: event.target.value }))
              }
              helperText={fieldErrors.baseUrgencyScore ?? 'Cộng thêm điểm từ câu trả lời người dân (0–100).'}
              error={Boolean(fieldErrors.baseUrgencyScore)}
            />

            <AppTextField
              id="defaultDepartmentType"
              label="Loại đơn vị"
              value={form.defaultDepartmentType}
              onChange={(event) =>
                setForm((prev) => ({
                  ...prev,
                  defaultDepartmentType: event.target.value,
                }))
              }
              required
              error={Boolean(fieldErrors.defaultDepartmentType)}
              helperText={fieldErrors.defaultDepartmentType}
            />
          </div>

          <AppTextarea
            id="description"
            label="Mô tả"
            value={form.description}
            onChange={(event) =>
              setForm((prev) => ({
                ...prev,
                description: event.target.value,
              }))
            }
            minRows={3}
            error={Boolean(fieldErrors.description)}
            helperText={fieldErrors.description}
          />

          <div className="space-y-3">
            <div>
              <p className="text-xs font-semibold text-muted-foreground">Tiêu chí nguy cấp áp dụng</p>
              <p className="mt-1 text-xs text-muted-foreground">
                Chọn câu hỏi hiển thị cho công dân khi chọn danh mục này.
              </p>
            </div>
            {activeCriteria.length === 0 ? (
              <p className="text-sm text-muted-foreground">
                Chưa có tiêu chí hoạt động. Thêm tại trang Tiêu chí nguy cấp.
              </p>
            ) : (
              <div className="space-y-2 rounded-xl border border-border p-3">
                {activeCriteria.map((criterion) => (
                  <AppCheckbox
                    key={criterion.code}
                    checked={form.enabledCriterionCodes.includes(criterion.code)}
                    onChange={(checked) => toggleCriterionCode(criterion.code, checked)}
                    label={criterion.label}
                    helperText={criterion.questionText}
                  />
                ))}
              </div>
            )}
            {fieldErrors.enabledCriterionCodes ? (
              <p className="text-sm text-destructive">{fieldErrors.enabledCriterionCodes}</p>
            ) : null}
          </div>

          <AppCheckbox
            checked={form.active}
            onChange={(checked) => setForm((prev) => ({ ...prev, active: checked }))}
            label="Đang hoạt động"
          />

          <div className="flex gap-3">
            <AppButton type="submit" loading={submitting}>
              {isEditing ? 'Lưu thay đổi' : 'Tạo danh mục'}
            </AppButton>
            {isEditing ? (
              <AppButton type="button" variant="outlined" onClick={resetForm} disabled={submitting}>
                Hủy
              </AppButton>
            ) : null}
          </div>
        </form>
      </AppSectionCard>

      <AppSectionCard
        title="Danh sách danh mục"
        description="Tất cả danh mục hiện có trong hệ thống."
      >
        {rowError ? <AppAlert severity="error">{rowError}</AppAlert> : null}
        <FilterableDataTable
          columns={categoryColumns}
          data={categories}
          rowKey={(category) => category.id}
          loading={loading}
          error={loadError}
          onRetry={() => void loadPageData()}
          retryLabel="Thử lại"
          emptyMessage="Chưa có danh mục nào."
          filteredEmptyMessage="Không có danh mục phù hợp."
          hasUnfilteredData={categories.length > 0}
          minTableWidth="min-w-[1120px]"
          className={rowError ? 'mt-4' : undefined}
        />
      </AppSectionCard>
      <AppConfirmDialog
        open={pendingToggle !== null}
        onClose={() => {
          if (!rowBusyId) {
            setPendingToggle(null);
          }
        }}
        onConfirm={() => void confirmToggleActive()}
        title={
          pendingToggle?.active
            ? `Vô hiệu hóa danh mục "${pendingToggle.name}"?`
            : `Kích hoạt lại danh mục "${pendingToggle?.name ?? ''}"?`
        }
        confirmLabel={pendingToggle?.active ? 'Vô hiệu hóa' : 'Kích hoạt'}
        confirmColor={pendingToggle?.active ? 'error' : 'primary'}
        confirming={rowBusyId !== null}
      />
    </div>
  );
}
