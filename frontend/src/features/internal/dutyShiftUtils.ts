import type { DutyShiftMe, InternalCaseDetail } from '@/features/internal/api/internalCaseApi';

export function onDutyForCase(
  duty: DutyShiftMe | null,
  handlingUnitId: string | null | undefined,
): boolean {
  if (!duty?.onDuty) {
    return false;
  }
  if (!handlingUnitId) {
    return true;
  }
  return duty.unitId === handlingUnitId;
}

export function onDutyForCaseDetail(duty: DutyShiftMe | null, detail: InternalCaseDetail): boolean {
  return onDutyForCase(duty, detail.handlingUnitId);
}
