import { getStoredUser } from '@/features/auth/authStorage';
import { getJwtJurisdictions } from '@/features/auth/jwtUtils';
import type { DutyShiftMe } from '@/features/internal/api/internalCaseApi';

export function canViewUnitRoster(): boolean {
  return getStoredUser()?.permissions?.includes('unit_shift:read') ?? false;
}

export function canManageUnitShifts(): boolean {
  return getStoredUser()?.permissions?.includes('unit_shift:modify') ?? false;
}

/** Resolve unit for roster view: active duty shift first, then JWT jurisdiction unit_id. */
export function resolveRosterUnitId(duty: DutyShiftMe | null | undefined): string | null {
  if (duty?.unitId) {
    return duty.unitId;
  }
  for (const jurisdiction of getJwtJurisdictions()) {
    if (jurisdiction.unit_id) {
      return jurisdiction.unit_id;
    }
  }
  return null;
}
