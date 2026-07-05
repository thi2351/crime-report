import { getStoredUser } from '@/features/auth/authStorage';
import { getJwtJurisdictions, isNationalScopeLevel } from '@/features/auth/jwtUtils';
import type { InternalCaseDetail } from '@/features/internal/api/internalCaseApi';

function matchesJurisdiction(provinceCode: string | null, wardCode: string | null): boolean {
  const user = getStoredUser();
  if (user?.scopeLevel && isNationalScopeLevel(user.scopeLevel)) {
    return true;
  }
  if (user?.roles?.includes('ADMIN')) {
    return true;
  }
  if (!provinceCode) {
    return false;
  }
  for (const j of getJwtJurisdictions()) {
    if (j.province_code && j.province_code !== provinceCode) {
      continue;
    }
    const level = j.scope_level?.toUpperCase() ?? '';
    if (isNationalScopeLevel(level) || level === 'ALL') {
      return true;
    }
    if (level === 'PROVINCE') {
      return true;
    }
    if (level === 'WARD') {
      if (!j.ward_code || j.ward_code === wardCode) {
        return true;
      }
    }
  }
  return false;
}

export function canMutateWithCaseLock(readOnlyLock: boolean): boolean {
  return !readOnlyLock;
}

export function isPrimaryOnCase(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  return Boolean(currentUserId && detail.primaryOfficerId === currentUserId);
}

export function canManageCaseTeam(detail: InternalCaseDetail): boolean {
  const user = getStoredUser();
  if (!user?.permissions?.includes('report_case:assign')) {
    return false;
  }
  if (!user.roles?.includes('COMMANDER') && !user.roles?.includes('ADMIN')) {
    return false;
  }
  return matchesJurisdiction(detail.location.provinceCode, detail.location.wardCode);
}

export function canClaimCase(detail: InternalCaseDetail): boolean {
  if (detail.primaryOfficerId) {
    return false;
  }
  if (detail.status !== 'NEW' && detail.status !== 'TRANSFERRED_TO_INVESTIGATION') {
    return false;
  }
  return getStoredUser()?.permissions?.includes('report_case:change_status') ?? false;
}

export function canResolveRouting(): boolean {
  return getStoredUser()?.permissions?.includes('report_case:reroute') ?? false;
}

export function canMutateAsStaff(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  if (!currentUserId || !detail.caseStaff?.length) {
    return isPrimaryOnCase(detail, currentUserId);
  }
  return detail.caseStaff.some((m) => m.userId === currentUserId);
}

export function canEditCaseNotes(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  if (!getStoredUser()?.permissions?.includes('report_case:change_status')) {
    return false;
  }
  return canMutateAsStaff(detail, currentUserId);
}

export function canAdjustRouting(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  if (detail.status === 'WAITING_FOR_TRANSFER') {
    return false;
  }
  if (detail.status !== 'VERIFYING' && detail.status !== 'TRANSFERRED_TO_INVESTIGATION') {
    return false;
  }
  if (!getStoredUser()?.permissions?.includes('report_case:reroute')) {
    return false;
  }
  if (isPrimaryOnCase(detail, currentUserId)) {
    return true;
  }
  return canManageCaseTeam(detail);
}

export function canTransferToInvestigation(
  detail: InternalCaseDetail,
  currentUserId: string | null,
): boolean {
  if (!currentUserId || detail.status !== 'VERIFYING') {
    return false;
  }
  if (!getStoredUser()?.permissions?.includes('report_case:change_status')) {
    return false;
  }
  return isPrimaryOnCase(detail, currentUserId);
}

export function canAccessTransferTab(
  detail: InternalCaseDetail,
  currentUserId: string | null,
): boolean {
  return canAdjustRouting(detail, currentUserId) || canTransferToInvestigation(detail, currentUserId);
}

export function canUploadEvidence(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  if (!currentUserId || !canMutateAsStaff(detail, currentUserId)) {
    return false;
  }
  const uploadPhases = ['VERIFYING', 'WAITING_FOR_TRANSFER', 'TRANSFERRED_TO_INVESTIGATION'] as const;
  if (!uploadPhases.includes(detail.status as (typeof uploadPhases)[number])) {
    return false;
  }
  return getStoredUser()?.permissions?.includes('evidence:upload_assigned') ?? false;
}

const SPAM_CLOSE_STATUSES = ['NEW', 'VERIFYING', 'TRANSFERRED_TO_INVESTIGATION'] as const;

const SPAM_CLOSE_ROLES = ['DUTY_OFFICER', 'INVESTIGATOR', 'COMMANDER', 'ADMIN'] as const;

const RESOLVE_CLOSE_STATUSES = [
  'VERIFYING',
  'WAITING_FOR_TRANSFER',
  'TRANSFERRED_TO_INVESTIGATION',
] as const;

export function canCloseCase(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  return canResolveCloseCase(detail, currentUserId) || canSpamCloseCase(detail, currentUserId);
}

export function canResolveCloseCase(
  detail: InternalCaseDetail,
  currentUserId: string | null,
): boolean {
  if (!currentUserId || !canMutateAsStaff(detail, currentUserId)) {
    return false;
  }
  if (!RESOLVE_CLOSE_STATUSES.includes(detail.status as (typeof RESOLVE_CLOSE_STATUSES)[number])) {
    return false;
  }
  return getStoredUser()?.permissions?.includes('report_case:change_status') ?? false;
}

export function canSpamCloseCase(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  if (!currentUserId || !canMutateAsStaff(detail, currentUserId)) {
    return false;
  }
  if (!SPAM_CLOSE_STATUSES.includes(detail.status as (typeof SPAM_CLOSE_STATUSES)[number])) {
    return false;
  }
  if (!getStoredUser()?.permissions?.includes('report_case:change_status')) {
    return false;
  }
  const roles = getStoredUser()?.roles ?? [];
  return SPAM_CLOSE_ROLES.some((role) => roles.includes(role));
}

export function canReopenCase(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  if (!currentUserId || !canMutateAsStaff(detail, currentUserId)) {
    return false;
  }
  if (detail.status !== 'RESOLVED' && detail.status !== 'SPAM') {
    return false;
  }
  return getStoredUser()?.permissions?.includes('report_case:change_status') ?? false;
}
