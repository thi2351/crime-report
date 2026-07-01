import { useEffect, useMemo, useState } from 'react';
import { Loader2, Pencil, Plus, Trash2 } from 'lucide-react';
import { toast } from 'sonner';

import { getStoredUser } from '@/features/auth/authStorage';
import { getJwtJurisdictions, isNationalScopeLevel } from '@/features/auth/jwtUtils';
import {
  createDutyShift,
  deleteDutyShift,
  listDutyShifts,
  listPoliceUnits,
  updateDutyShift,
  type CreateDutyShiftBody,
  type DutyShift,
  type DutyShiftRole,
} from '@/features/internal/api/dutyShiftApi';
import { canManageUnitShifts } from '@/features/internal/dutyShiftAccess';
import { useUnitDutyShifts } from '@/features/internal/hooks/useUnitDutyShifts';
import {
  dutyShiftErrorMessage,
  dutyShiftRoleLabel,
  formatWeekLabel,
  fromDatetimeLocalValue,
  toDatetimeLocalValue,
  weekRangeFromAnchor,
} from '@/features/internal/dutyShiftUi';
import { formatInternalDate } from '@/features/internal/internalCaseUi';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';

const COPY = {
  title: 'Sắp xếp ca trực',
  subtitle: 'Tạo và chỉnh sửa ca trực cho đơn vị trong phạm vi quản lý',
  noPermission: 'Bạn không có quyền sắp xếp ca trực.',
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
  loadUnitsError: 'Không thể tải danh sách đơn vị.',
  loadShiftsError: 'Không thể tải ca trực.',
  retry: 'Thử lại',
  empty: 'Chưa có ca trực trong tuần này.',
  successCreate: 'Đã tạo ca trực',
  successUpdate: 'Đã cập nhật ca trực',
  successDelete: 'Đã xóa ca trực',
  formError: 'Không thể lưu ca trực. Thử lại.',
  deleteError: 'Không thể xóa ca trực. Thử lại.',
  requiredOfficer: 'Chọn hoặc nhập cán bộ.',
  requiredTimes: 'Nhập thời gian bắt đầu và kết thúc.',
  colOfficer: 'Cán bộ',
  colRole: 'Vai trò',
  colStart: 'Bắt đầu',
  colEnd: 'Kết thúc',
  colStatus: 'Trạng thái',
  colActions: 'Thao tác',
  activeBadge: 'Đang trực',
  inactiveBadge: 'Ngoài ca',
  weekPrev: 'Tuần trước',
  weekNext: 'Tuần sau',
} as const;

type OfficerOption = { userId: string; displayName: string };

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

function resolvePoliceUnitQuery(): { provinceCode?: string; wardCode?: string } {
  const user = getStoredUser();
  if (user?.roles?.includes('ADMIN') || isNationalScopeLevel(user?.scopeLevel ?? '')) {
    return {};
  }
  const jurisdiction = getJwtJurisdictions()[0];
  if (!jurisdiction) return {};
  const level = jurisdiction.scope_level?.toUpperCase() ?? '';
  if (level === 'PROVINCE' || level === 'ALL') {
    return { provinceCode: jurisdiction.province_code ?? undefined };
  }
  return {
    provinceCode: jurisdiction.province_code ?? undefined,
    wardCode: jurisdiction.ward_code ?? undefined,
  };
}

function dedupeOfficers(shifts: DutyShift[]): OfficerOption[] {
  const map = new Map<string, OfficerOption>();
  for (const shift of shifts) {
    map.set(shift.userId, { userId: shift.userId, displayName: shift.officerDisplayName });
  }
  return Array.from(map.values()).sort((a, b) => a.displayName.localeCompare(b.displayName, 'vi'));
}

export function DutyShiftSchedulePage() {
  const canManage = canManageUnitShifts();
  const [units, setUnits] = useState<Array<{ id: string; name: string }>>([]);
  const [unitsLoading, setUnitsLoading] = useState(true);
  const [unitsError, setUnitsError] = useState<string | null>(null);
  const [selectedUnitId, setSelectedUnitId] = useState<string>('');
  const [weekAnchor, setWeekAnchor] = useState(() => new Date());
  const weekRange = useMemo(() => weekRangeFromAnchor(weekAnchor), [weekAnchor]);
  const { shifts, loading, error, refetch } = useUnitDutyShifts(selectedUnitId || null, weekRange);
  const [officerOptions, setOfficerOptions] = useState<OfficerOption[]>([]);

  const [formOpen, setFormOpen] = useState(false);
  const [editingShift, setEditingShift] = useState<DutyShift | null>(null);
  const [form, setForm] = useState<ShiftFormState>(EMPTY_FORM);
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const [deleteTarget, setDeleteTarget] = useState<DutyShift | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    if (!canManage) return;
    let cancelled = false;
    setUnitsLoading(true);
    setUnitsError(null);
    void listPoliceUnits(resolvePoliceUnitQuery())
      .then((rows) => {
        if (cancelled) return;
        const mapped = rows.map((u) => ({ id: u.id, name: u.name }));
        setUnits(mapped);
        if (mapped.length > 0) {
          setSelectedUnitId((prev) => prev || mapped[0].id);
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
  }, [canManage]);

  useEffect(() => {
    if (!selectedUnitId) {
      setOfficerOptions([]);
      return;
    }
    let cancelled = false;
    void listDutyShifts({ unitId: selectedUnitId })
      .then((rows) => {
        if (!cancelled) setOfficerOptions(dedupeOfficers(rows));
      })
      .catch(() => {
        if (!cancelled) setOfficerOptions([]);
      });
    return () => {
      cancelled = true;
    };
  }, [selectedUnitId]);

  function openCreateForm() {
    setEditingShift(null);
    const now = new Date();
    const end = new Date(now);
    end.setHours(end.getHours() + 8);
    setForm({
      ...EMPTY_FORM,
      startsAt: toDatetimeLocalValue(now.toISOString()),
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
    if (!selectedUnitId) return;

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
        await createDutyShift(selectedUnitId, body);
        toast.success(COPY.successCreate);
      }
      setFormOpen(false);
      resetForm();
      await refetch();
      const rows = await listDutyShifts({ unitId: selectedUnitId });
      setOfficerOptions(dedupeOfficers(rows));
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
    } catch (err) {
      toast.error(dutyShiftErrorMessage(err, COPY.deleteError));
    } finally {
      setDeleting(false);
    }
  }

  if (!canManage) {
    return (
      <div className="mx-auto max-w-[1200px] px-6 py-7">
        <h1 className="text-xl font-semibold text-foreground">{COPY.title}</h1>
        <p className="mt-4 text-sm text-muted-foreground">{COPY.noPermission}</p>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-[1200px] px-6 py-7">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-foreground">{COPY.title}</h1>
          <p className="mt-1 text-sm text-muted-foreground">{COPY.subtitle}</p>
        </div>
        <Button type="button" onClick={openCreateForm} disabled={!selectedUnitId}>
          <Plus className="h-4 w-4" />
          {COPY.addShift}
        </Button>
      </div>

      <div className="mt-5 flex flex-wrap items-end gap-4">
        <div className="min-w-[220px] flex-1">
          <Label htmlFor="unit-select">{COPY.unitLabel}</Label>
          <Select
            value={selectedUnitId}
            onValueChange={setSelectedUnitId}
            disabled={unitsLoading || units.length === 0}
          >
            <SelectTrigger id="unit-select" className="mt-1">
              <SelectValue placeholder={COPY.unitPlaceholder} />
            </SelectTrigger>
            <SelectContent>
              {units.map((unit) => (
                <SelectItem key={unit.id} value={unit.id}>
                  {unit.name}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
        <div className="flex gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => {
              const prev = new Date(weekAnchor);
              prev.setDate(prev.getDate() - 7);
              setWeekAnchor(prev);
            }}
          >
            {COPY.weekPrev}
          </Button>
          <span className="flex items-center text-sm font-medium">{formatWeekLabel(weekAnchor)}</span>
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => {
              const next = new Date(weekAnchor);
              next.setDate(next.getDate() + 7);
              setWeekAnchor(next);
            }}
          >
            {COPY.weekNext}
          </Button>
        </div>
      </div>

      {unitsError && (
        <p className="mt-3 text-sm text-destructive">{unitsError}</p>
      )}

      {error && (
        <div className="mt-4 rounded-lg border border-destructive/30 bg-destructive/5 px-4 py-3 text-sm">
          <p className="text-destructive">{COPY.loadShiftsError}</p>
          <Button type="button" variant="outline" size="sm" className="mt-2" onClick={() => void refetch()}>
            {COPY.retry}
          </Button>
        </div>
      )}

      <div className="mt-4 overflow-hidden rounded-lg border border-border bg-card">
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{COPY.colOfficer}</TableHead>
              <TableHead>{COPY.colRole}</TableHead>
              <TableHead>{COPY.colStart}</TableHead>
              <TableHead>{COPY.colEnd}</TableHead>
              <TableHead>{COPY.colStatus}</TableHead>
              <TableHead className="text-right">{COPY.colActions}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading || unitsLoading ? (
              <TableRow>
                <TableCell colSpan={6} className="py-8 text-center text-sm text-muted-foreground">
                  <Loader2 className="mx-auto h-5 w-5 animate-spin" />
                </TableCell>
              </TableRow>
            ) : shifts.length === 0 ? (
              <TableRow>
                <TableCell colSpan={6} className="py-10 text-center text-sm text-muted-foreground">
                  {COPY.empty}
                </TableCell>
              </TableRow>
            ) : (
              shifts.map((shift) => (
                <TableRow key={shift.id}>
                  <TableCell className="font-medium">{shift.officerDisplayName}</TableCell>
                  <TableCell>{dutyShiftRoleLabel(shift.roleOnDuty)}</TableCell>
                  <TableCell>{formatInternalDate(shift.startsAt)}</TableCell>
                  <TableCell>{formatInternalDate(shift.endsAt)}</TableCell>
                  <TableCell>
                    {shift.activeNow ? (
                      <Badge className="bg-emerald-100 text-emerald-900 hover:bg-emerald-100">
                        {COPY.activeBadge}
                      </Badge>
                    ) : (
                      <Badge variant="secondary">{COPY.inactiveBadge}</Badge>
                    )}
                  </TableCell>
                  <TableCell className="text-right">
                    <div className="inline-flex gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="h-8 w-8 p-0"
                        aria-label={COPY.editShift}
                        onClick={() => openEditForm(shift)}
                      >
                        <Pencil className="h-4 w-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="h-8 w-8 p-0"
                        aria-label={COPY.deleteShift}
                        onClick={() => setDeleteTarget(shift)}
                      >
                        <Trash2 className="h-4 w-4 text-destructive" />
                      </Button>
                    </div>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </div>

      <Dialog
        open={formOpen}
        onOpenChange={(next) => {
          if (!next) resetForm();
          setFormOpen(next);
        }}
      >
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle>{editingShift ? COPY.editShift : COPY.addShift}</DialogTitle>
            <DialogDescription>
              {editingShift
                ? 'Chỉnh sửa thời gian ca trực. Vai trò và cán bộ không đổi khi sửa.'
                : 'Tạo ca trực mới cho cán bộ trong đơn vị.'}
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-3">
            {!editingShift && (
              <>
                <div>
                  <Label>{COPY.officerLabel}</Label>
                  <Select
                    value={form.userId}
                    onValueChange={(value) => setForm((f) => ({ ...f, userId: value, manualUserId: '' }))}
                  >
                    <SelectTrigger className="mt-1">
                      <SelectValue placeholder={COPY.officerPlaceholder} />
                    </SelectTrigger>
                    <SelectContent>
                      {officerOptions.map((officer) => (
                        <SelectItem key={officer.userId} value={officer.userId}>
                          {officer.displayName}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <Input
                    className="mt-2"
                    placeholder={COPY.officerUuidHint}
                    value={form.manualUserId}
                    onChange={(e) =>
                      setForm((f) => ({ ...f, manualUserId: e.target.value, userId: '' }))
                    }
                    disabled={submitting}
                  />
                </div>
                <div>
                  <Label>{COPY.roleLabel}</Label>
                  <Select
                    value={form.roleOnDuty}
                    onValueChange={(value) =>
                      setForm((f) => ({ ...f, roleOnDuty: value as DutyShiftRole }))
                    }
                  >
                    <SelectTrigger className="mt-1">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="DUTY_OFFICER">{dutyShiftRoleLabel('DUTY_OFFICER')}</SelectItem>
                      <SelectItem value="INVESTIGATOR">{dutyShiftRoleLabel('INVESTIGATOR')}</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
              </>
            )}

            <div>
              <Label htmlFor="shift-start">{COPY.startLabel}</Label>
              <Input
                id="shift-start"
                type="datetime-local"
                className="mt-1"
                value={form.startsAt}
                onChange={(e) => setForm((f) => ({ ...f, startsAt: e.target.value }))}
                disabled={submitting}
              />
            </div>
            <div>
              <Label htmlFor="shift-end">{COPY.endLabel}</Label>
              <Input
                id="shift-end"
                type="datetime-local"
                className="mt-1"
                value={form.endsAt}
                onChange={(e) => setForm((f) => ({ ...f, endsAt: e.target.value }))}
                disabled={submitting}
              />
            </div>

            {formError && <p className="text-sm text-red-600">{formError}</p>}
          </div>

          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => setFormOpen(false)} disabled={submitting}>
              {COPY.cancel}
            </Button>
            <Button type="button" onClick={() => void handleSubmit()} disabled={submitting}>
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              {editingShift ? COPY.save : COPY.create}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <AlertDialog open={Boolean(deleteTarget)} onOpenChange={(open) => !open && setDeleteTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{COPY.deleteShift}</AlertDialogTitle>
            <AlertDialogDescription>{COPY.deleteConfirm}</AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>{COPY.cancel}</AlertDialogCancel>
            <AlertDialogAction onClick={() => void handleDelete()} disabled={deleting}>
              {deleting && <Loader2 className="h-4 w-4 animate-spin" />}
              {COPY.deleteShift}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
