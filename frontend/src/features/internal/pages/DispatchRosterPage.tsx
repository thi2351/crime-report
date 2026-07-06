import { useCallback, useEffect, useMemo, useState } from 'react';
import { Plus } from 'lucide-react';
import { toast } from 'sonner';

import { getStoredUser } from '@/features/auth/authStorage';
import { getJwtJurisdictions, isNationalScopeLevel } from '@/features/auth/jwtUtils';
import { listProvinces, listWards, type ProvinceItem, type WardItem } from '@/features/report-case/api/locationApi';
import {
  createDutyShift,
  deleteDutyShift,
  getDispatchMatrix,
  listDutyShifts,
  listPoliceUnits,
  updateDutyShift,
  type CreateDutyShiftBody,
  type DispatchMatrix,
  type DutyShift,
  type DutyShiftRole,
} from '@/features/internal/api/dutyShiftApi';
import {
  canManageUnitShifts,
  canViewUnitRoster,
  resolveRosterUnitId,
} from '@/features/internal/dutyShiftAccess';
import { DutyShiftLiveDashboard } from '@/features/internal/components/DutyShiftLiveDashboard';
import { DutyShiftWeekCalendar } from '@/features/internal/components/DutyShiftWeekCalendar';
import { useMyDutyShift } from '@/features/internal/hooks/useMyDutyShift';
import { useUnitDutyShifts } from '@/features/internal/hooks/useUnitDutyShifts';
import { useLiveNotifications } from '@/features/internal/hooks/useLiveNotifications';
import {
  dutyShiftErrorMessage,
  dutyShiftRoleLabel,
  fromDatetimeLocalValue,
  toDatetimeLocalValue,
  weekRangeFromAnchor,
} from '@/features/internal/dutyShiftUi';
import {
  AppAlert,
  AppButton,
  AppConfirmDialog,
  AppDialog,
  AppEmptyState,
  AppPageHeader,
  AppSelect,
  AppTextField,
} from '@/shared/components/app';

const COPY = {
  title: 'Lịch ca trực',
  subtitleView: 'Xem lịch ca trực và tải vụ việc trong đơn vị của bạn',
  subtitleManage: 'Xem và sắp xếp ca trực cho đơn vị trong phạm vi quản lý',
  noPermission: 'Bạn không có quyền xem lịch ca trực đơn vị.',
  noUnit: 'Không xác định được đơn vị. Cần ca trực đang hoạt động hoặc phân công đơn vị trong hồ sơ.',
  loadUnitsError: 'Không thể tải danh sách đơn vị.',
  provinceLabel: 'Tỉnh / Thành phố',
  provincePlaceholder: 'Chọn tỉnh / TP',
  allProvinces: 'Tất cả tỉnh / TP',
  wardLabel: 'Phường / Xã',
  wardPlaceholder: 'Chọn phường / xã',
  allWards: 'Tất cả phường / xã',
  unitLabel: 'Đơn vị',
  unitPlaceholder: 'Chọn đơn vị',
  addShift: 'Thêm ca trực',
  editShift: 'Sửa ca trực',
  deleteShift: 'Xóa ca trực',
  deleteConfirm: 'Xóa ca trực này? Hành động không thể hoàn tác.',
  cancel: 'Hủy',
  save: 'Lưu',
  create: 'Tạo ca trực',
  officerLabel: 'Cán bộ',
  officerPlaceholder: 'Chọn cán bộ',
  officerUuidHint: 'Hoặc nhập UUID cán bộ',
  roleLabel: 'Vai trò',
  startLabel: 'Bắt đầu',
  endLabel: 'Kết thúc',
  successCreate: 'Đã tạo ca trực',
  successUpdate: 'Đã cập nhật ca trực',
  successDelete: 'Đã xóa ca trực',
  formError: 'Không thể lưu ca trực. Thử lại.',
  deleteError: 'Không thể xóa ca trực. Thử lại.',
  requiredOfficer: 'Chọn hoặc nhập cán bộ.',
  requiredTimes: 'Nhập thời gian bắt đầu và kết thúc.',
} as const;

type OfficerOption = { userId: string; displayName: string };
type RoleFilter = '' | DutyShiftRole;

type ShiftFormState = {
  userId: string;
  manualUserId: string;
  roleOnDuty: DutyShiftRole;
  startsAt: string;
  endsAt: string;
};

const EMPTY_FORM: ShiftFormState = {
  userId: '',
  manualUserId: '',
  roleOnDuty: 'DUTY_OFFICER',
  startsAt: '',
  endsAt: '',
};

function deriveRosterScopeInfo(): {
  isAdminUser: boolean;
  scopeLevel: string;
  jwtProvinceCode: string | null;
  jwtWardCode: string | null;
} {
  const user = getStoredUser();
  const isAdminUser =
    (user?.roles?.includes('ADMIN') ?? false) ||
    (user?.permissions?.includes('crime_category:manage') ?? false);
  const jurisdiction = getJwtJurisdictions()[0];
  const scopeLevel = (user?.scopeLevel ?? jurisdiction?.scope_level ?? 'WARD').toUpperCase();
  return {
    isAdminUser,
    scopeLevel,
    jwtProvinceCode: jurisdiction?.province_code ?? null,
    jwtWardCode: jurisdiction?.ward_code ?? null,
  };
}

function dedupeOfficers(shifts: DutyShift[]): OfficerOption[] {
  const map = new Map<string, OfficerOption>();
  for (const shift of shifts) {
    map.set(shift.userId, { userId: shift.userId, displayName: shift.officerDisplayName });
  }
  return Array.from(map.values()).sort((a, b) => a.displayName.localeCompare(b.displayName, 'vi'));
}

export function DispatchRosterPage() {
  const canView = canViewUnitRoster();
  const canManage = canManageUnitShifts();
  const { duty, loading: dutyLoading } = useMyDutyShift();
  const viewerUnitId = useMemo(() => resolveRosterUnitId(duty), [duty]);

  const { isAdminUser, scopeLevel, jwtProvinceCode, jwtWardCode } = useMemo(
    () => deriveRosterScopeInfo(),
    [],
  );

  // Whether to show cascading province/ward selectors
  const showProvinceSelector = canManage && (isAdminUser || isNationalScopeLevel(scopeLevel));
  const showWardSelector =
    canManage &&
    (isAdminUser ||
      isNationalScopeLevel(scopeLevel) ||
      scopeLevel === 'PROVINCE' ||
      scopeLevel === 'ALL');

  const [provinces, setProvinces] = useState<ProvinceItem[]>([]);
  const [wards, setWards] = useState<WardItem[]>([]);
  const [cascadeProvinceCode, setCascadeProvinceCode] = useState('');
  const [cascadeWardCode, setCascadeWardCode] = useState('');

  const [units, setUnits] = useState<Array<{ id: string; name: string }>>([]);
  const [unitsLoading, setUnitsLoading] = useState(canManage);
  const [unitsError, setUnitsError] = useState<string | null>(null);
  const [selectedUnitId, setSelectedUnitId] = useState('');

  const unitId = canManage ? selectedUnitId || null : viewerUnitId;

  const [weekAnchor, setWeekAnchor] = useState(() => new Date());
  const weekRange = useMemo(() => weekRangeFromAnchor(weekAnchor), [weekAnchor]);

  const [officerSearch, setOfficerSearch] = useState('');
  const [roleFilter, setRoleFilter] = useState<RoleFilter>('');

  const { shifts, loading, refreshing, error, refetch } = useUnitDutyShifts(unitId, weekRange);

  const [dispatchMatrix, setDispatchMatrix] = useState<DispatchMatrix | null>(null);
  const [officerOptions, setOfficerOptions] = useState<OfficerOption[]>([]);

  const [formOpen, setFormOpen] = useState(false);
  const [editingShift, setEditingShift] = useState<DutyShift | null>(null);
  const [form, setForm] = useState<ShiftFormState>(EMPTY_FORM);
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<DutyShift | null>(null);
  const [deleting, setDeleting] = useState(false);

  // Load provinces if cascading selectors are shown (ward selector also needs
  // the province list to resolve the auto-set province code to its numeric id)
  useEffect(() => {
    if (!showProvinceSelector && !showWardSelector) return;
    listProvinces().then(setProvinces).catch(() => {});
  }, [showProvinceSelector, showWardSelector]);

  // Auto-set province for province-scope users so wards can load
  useEffect(() => {
    if (showProvinceSelector || !showWardSelector || !jwtProvinceCode) return;
    setCascadeProvinceCode(jwtProvinceCode);
  }, [showProvinceSelector, showWardSelector, jwtProvinceCode]);

  // Load wards when a province is selected
  useEffect(() => {
    if (!cascadeProvinceCode) { setWards([]); setCascadeWardCode(''); return; }
    const province = provinces.find((p) => p.code === cascadeProvinceCode);
    if (!province) {
      // provinces may not be loaded yet (province-scope user); skip clearing wards
      return;
    }
    listWards(province.id).then(setWards).catch(() => setWards([]));
  }, [cascadeProvinceCode, provinces]);

  // Load units filtered by cascade province/ward selection
  useEffect(() => {
    if (!canManage) return;
    let cancelled = false;
    setUnitsLoading(true);
    setUnitsError(null);

    // Build query: if cascade selectors exist use them, otherwise fall back to JWT scope
    const query: { provinceCode?: string; wardCode?: string } = {};
    if (showProvinceSelector || showWardSelector) {
      const effectiveProvince = cascadeProvinceCode || jwtProvinceCode || undefined;
      const effectiveWard = cascadeWardCode || jwtWardCode || undefined;
      if (effectiveProvince) query.provinceCode = effectiveProvince;
      if (effectiveWard) query.wardCode = effectiveWard;
    } else {
      // Ward-scope: use JWT province + ward directly
      if (jwtProvinceCode) query.provinceCode = jwtProvinceCode;
      if (jwtWardCode) query.wardCode = jwtWardCode;
    }

    void listPoliceUnits(query)
      .then((rows) => {
        if (cancelled) return;
        const mapped = rows.map((u) => ({ id: u.id, name: u.name }));
        setUnits(mapped);
        if (mapped.length > 0) {
          setSelectedUnitId((prev) => {
            if (prev && mapped.some((u) => u.id === prev)) return prev;
            if (viewerUnitId && mapped.some((u) => u.id === viewerUnitId)) return viewerUnitId;
            return mapped[0].id;
          });
        } else {
          setSelectedUnitId('');
        }
      })
      .catch(() => {
        if (!cancelled) setUnitsError(COPY.loadUnitsError);
      })
      .finally(() => {
        if (!cancelled) setUnitsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [canManage, viewerUnitId, cascadeProvinceCode, cascadeWardCode, showProvinceSelector, showWardSelector, jwtProvinceCode, jwtWardCode]);

  const loadDispatchMatrix = useCallback(async () => {
    if (!unitId) {
      setDispatchMatrix(null);
      return;
    }
    try {
      const matrix = await getDispatchMatrix({ unitId });
      setDispatchMatrix(matrix);
    } catch {
      setDispatchMatrix(null);
    }
  }, [unitId]);

  useEffect(() => {
    void loadDispatchMatrix();
  }, [loadDispatchMatrix]);

  // Live push (Story 21.4b): reflects the same event stream as the officer queue so the
  // dashboard doesn't rely on a manual refetch after mutations to notice unrelated changes.
  useLiveNotifications(() => {
    void loadDispatchMatrix();
  });

  useEffect(() => {
    if (!unitId || !canManage) {
      setOfficerOptions([]);
      return;
    }
    let cancelled = false;
    void listDutyShifts({ unitId })
      .then((rows) => {
        if (!cancelled) setOfficerOptions(dedupeOfficers(rows));
      })
      .catch(() => {
        if (!cancelled) setOfficerOptions([]);
      });
    return () => {
      cancelled = true;
    };
  }, [unitId, canManage, shifts.length]);

  function openCreateForm(day?: Date, officerUserId?: string) {
    setEditingShift(null);
    const start = day ? new Date(day) : new Date();
    if (day) start.setHours(8, 0, 0, 0);
    const end = new Date(start);
    end.setHours(end.getHours() + 8);
    setForm({
      ...EMPTY_FORM,
      userId: officerUserId ?? '',
      startsAt: toDatetimeLocalValue(start.toISOString()),
      endsAt: toDatetimeLocalValue(end.toISOString()),
    });
    setFormError(null);
    setFormOpen(true);
  }

  function openEditForm(shift: DutyShift) {
    setEditingShift(shift);
    setForm({
      userId: shift.userId,
      manualUserId: '',
      roleOnDuty: (shift.roleOnDuty as DutyShiftRole) || 'DUTY_OFFICER',
      startsAt: toDatetimeLocalValue(shift.startsAt),
      endsAt: toDatetimeLocalValue(shift.endsAt),
    });
    setFormError(null);
    setFormOpen(true);
  }

  function resetForm() {
    setForm(EMPTY_FORM);
    setFormError(null);
    setEditingShift(null);
  }

  async function handleSubmit() {
    const userId = form.userId || form.manualUserId.trim();
    if (!userId) {
      setFormError(COPY.requiredOfficer);
      return;
    }
    if (!form.startsAt || !form.endsAt) {
      setFormError(COPY.requiredTimes);
      return;
    }
    if (!unitId) return;

    setSubmitting(true);
    setFormError(null);
    try {
      if (editingShift) {
        await updateDutyShift(editingShift.id, {
          startsAt: fromDatetimeLocalValue(form.startsAt),
          endsAt: fromDatetimeLocalValue(form.endsAt),
        });
        toast.success(COPY.successUpdate);
      } else {
        const body: CreateDutyShiftBody = {
          userId,
          roleOnDuty: form.roleOnDuty,
          startsAt: fromDatetimeLocalValue(form.startsAt),
          endsAt: fromDatetimeLocalValue(form.endsAt),
        };
        await createDutyShift(unitId, body);
        toast.success(COPY.successCreate);
      }
      setFormOpen(false);
      resetForm();
      await refetch();
      await loadDispatchMatrix();
      if (canManage && unitId) {
        const rows = await listDutyShifts({ unitId });
        setOfficerOptions(dedupeOfficers(rows));
      }
    } catch (err) {
      setFormError(dutyShiftErrorMessage(err, COPY.formError));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleDelete() {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await deleteDutyShift(deleteTarget.id);
      toast.success(COPY.successDelete);
      setDeleteTarget(null);
      await refetch();
      await loadDispatchMatrix();
    } catch (err) {
      toast.error(dutyShiftErrorMessage(err, COPY.deleteError));
    } finally {
      setDeleting(false);
    }
  }

  if (!canView && !canManage) {
    return (
      <div className="mx-auto w-full px-6 py-7">
        <AppPageHeader title={COPY.title} />
        <div className="mt-4">
          <AppEmptyState title={COPY.noPermission} />
        </div>
      </div>
    );
  }

  if (!canManage && !dutyLoading && !viewerUnitId) {
    return (
      <div className="mx-auto w-full px-6 py-7">
        <AppPageHeader title={COPY.title} />
        <div className="mt-4">
          <AppEmptyState title={COPY.noUnit} />
        </div>
      </div>
    );
  }

  const calendarLoading = loading || (canManage && unitsLoading) || (!canManage && dutyLoading);

  return (
    <div className="mx-auto w-full px-6 py-7 pb-20">
      <AppPageHeader
        title={COPY.title}
        subtitle={canManage ? COPY.subtitleManage : COPY.subtitleView}
        actions={
          canManage ? (
            <AppButton
              type="button"
              onClick={() => openCreateForm()}
              disabled={!unitId || unitsLoading}
              startIcon={<Plus className="h-4 w-4" />}
            >
              {COPY.addShift}
            </AppButton>
          ) : null
        }
      />

      {canManage && (
        <div className="mt-4 mb-4 flex flex-wrap items-end gap-3">
          {showProvinceSelector && (
            <div className="min-w-[200px] max-w-xs">
              <AppSelect
                label={COPY.provinceLabel}
                value={cascadeProvinceCode}
                onChange={(v) => { setCascadeProvinceCode(v); setCascadeWardCode(''); setSelectedUnitId(''); }}
                disabled={provinces.length === 0}
                placeholder={COPY.provincePlaceholder}
                options={[
                  { value: '', label: COPY.allProvinces },
                  ...provinces.map((p) => ({ value: p.code, label: p.name })),
                ]}
              />
            </div>
          )}
          {showWardSelector && (
            <div className="min-w-[200px] max-w-xs">
              <AppSelect
                label={COPY.wardLabel}
                value={cascadeWardCode}
                onChange={(v) => { setCascadeWardCode(v); setSelectedUnitId(''); }}
                disabled={wards.length === 0}
                placeholder={COPY.wardPlaceholder}
                options={[
                  { value: '', label: COPY.allWards },
                  ...wards.map((w) => ({ value: w.code, label: w.name })),
                ]}
              />
            </div>
          )}
          <div className="min-w-[200px] max-w-xs">
            <AppSelect
              id="unit-select"
              label={COPY.unitLabel}
              value={selectedUnitId}
              onChange={setSelectedUnitId}
              disabled={unitsLoading || units.length === 0}
              placeholder={COPY.unitPlaceholder}
              options={units.map((unit) => ({ value: unit.id, label: unit.name }))}
              errorText={unitsError ?? undefined}
            />
          </div>
        </div>
      )}

      {dispatchMatrix && <DutyShiftLiveDashboard matrix={dispatchMatrix} />}

      {error && (
        <div className="mb-4">
          <AppAlert severity="error">
            {error}{' '}
            <AppButton variant="text" color="error" onClick={() => void refetch()}>
              Thử lại
            </AppButton>
          </AppAlert>
        </div>
      )}

      <DutyShiftWeekCalendar
        shifts={shifts}
        weekAnchor={weekAnchor}
        onWeekChange={setWeekAnchor}
        officerSearch={officerSearch}
        onOfficerSearchChange={setOfficerSearch}
        roleFilter={roleFilter}
        onRoleFilterChange={setRoleFilter}
        canManage={canManage}
        onShiftClick={canManage ? openEditForm : undefined}
        onAddShift={canManage ? openCreateForm : undefined}
        loading={calendarLoading && shifts.length === 0}
        refreshing={refreshing}
      />

      {canManage && (
        <>
          <AppDialog
            open={formOpen}
            onClose={() => {
              resetForm();
              setFormOpen(false);
            }}
            title={editingShift ? COPY.editShift : COPY.addShift}
            description={
              editingShift
                ? 'Chỉnh sửa thời gian ca trực. Vai trò và cán bộ không đổi khi sửa.'
                : 'Tạo ca trực mới cho cán bộ trong đơn vị.'
            }
            actions={
              <>
                {editingShift ? (
                  <AppButton
                    type="button"
                    variant="outlined"
                    color="error"
                    onClick={() => {
                      setDeleteTarget(editingShift);
                      setFormOpen(false);
                    }}
                    disabled={submitting}
                  >
                    {COPY.deleteShift}
                  </AppButton>
                ) : null}
                <div className="flex gap-2">
                  <AppButton
                    type="button"
                    variant="text"
                    onClick={() => setFormOpen(false)}
                    disabled={submitting}
                  >
                    {COPY.cancel}
                  </AppButton>
                  <AppButton
                    type="button"
                    onClick={() => void handleSubmit()}
                    disabled={submitting}
                    loading={submitting}
                  >
                    {editingShift ? COPY.save : COPY.create}
                  </AppButton>
                </div>
              </>
            }
          >
            <div className="space-y-4">
              {!editingShift && (
                <>
                  <div className="space-y-2">
                    <AppSelect
                      label={COPY.officerLabel}
                      value={form.userId}
                      onChange={(value) =>
                        setForm((f) => ({ ...f, userId: value, manualUserId: '' }))
                      }
                      placeholder={COPY.officerPlaceholder}
                      options={officerOptions.map((officer) => ({
                        value: officer.userId,
                        label: officer.displayName,
                      }))}
                    />
                    <div className="flex items-center gap-2">
                      <span className="h-px flex-1 bg-border" />
                      <span className="text-[11px] font-medium uppercase text-muted-foreground">
                        Hoặc
                      </span>
                      <span className="h-px flex-1 bg-border" />
                    </div>
                    <AppTextField
                      placeholder={COPY.officerUuidHint}
                      value={form.manualUserId}
                      onChange={(e) =>
                        setForm((f) => ({ ...f, manualUserId: e.target.value, userId: '' }))
                      }
                      disabled={submitting}
                    />
                  </div>
                  <AppSelect
                    label={COPY.roleLabel}
                    value={form.roleOnDuty}
                    onChange={(value) =>
                      setForm((f) => ({ ...f, roleOnDuty: value as DutyShiftRole }))
                    }
                    options={[
                      {
                        value: 'DUTY_OFFICER',
                        label: dutyShiftRoleLabel('DUTY_OFFICER'),
                      },
                      {
                        value: 'INVESTIGATOR',
                        label: dutyShiftRoleLabel('INVESTIGATOR'),
                      },
                    ]}
                  />
                </>
              )}

              <div className="flex flex-col gap-4 sm:flex-row sm:gap-3">
                <div className="flex-1">
                  <AppTextField
                    id="shift-start"
                    type="datetime-local"
                    label={COPY.startLabel}
                    value={form.startsAt}
                    onChange={(e) => setForm((f) => ({ ...f, startsAt: e.target.value }))}
                    disabled={submitting}
                    slotProps={{ inputLabel: { shrink: true } }}
                  />
                </div>
                <div className="flex-1">
                  <AppTextField
                    id="shift-end"
                    type="datetime-local"
                    label={COPY.endLabel}
                    value={form.endsAt}
                    onChange={(e) => setForm((f) => ({ ...f, endsAt: e.target.value }))}
                    disabled={submitting}
                    slotProps={{ inputLabel: { shrink: true } }}
                  />
                </div>
              </div>

              {formError ? <AppAlert severity="error">{formError}</AppAlert> : null}
            </div>
          </AppDialog>

          <AppConfirmDialog
            open={Boolean(deleteTarget)}
            onClose={() => setDeleteTarget(null)}
            onConfirm={() => void handleDelete()}
            title={COPY.deleteShift}
            description={COPY.deleteConfirm}
            confirmLabel={COPY.deleteShift}
            cancelLabel={COPY.cancel}
            confirming={deleting}
            confirmColor="error"
          />
        </>
      )}
    </div>
  );
}
