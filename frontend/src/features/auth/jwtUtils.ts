import { getAccessToken } from '@/features/auth/authStorage';

export type JwtJurisdiction = {
  scope_level: string;
  province_code?: string | null;
  ward_code?: string | null;
  unit_id?: string | null;
};

function decodeBase64Url(segment: string): string {
  const base64 = segment.replace(/-/g, '+').replace(/_/g, '/');
  const padding = base64.length % 4 === 0 ? '' : '='.repeat(4 - (base64.length % 4));
  return atob(base64 + padding);
}

function getJwtPayload(): Record<string, unknown> | null {
  const token = getAccessToken();
  if (!token) return null;
  const parts = token.split('.');
  if (parts.length < 2) return null;
  try {
    return JSON.parse(decodeBase64Url(parts[1])) as Record<string, unknown>;
  } catch {
    return null;
  }
}

/** JWT `sub` claim = internal user UUID (matches assignedOfficerId). */
export function getAccessTokenSubject(): string | null {
  const payload = getJwtPayload();
  const sub = payload?.sub;
  return typeof sub === 'string' ? sub : null;
}

export function getJwtJurisdictions(): JwtJurisdiction[] {
  const payload = getJwtPayload();
  const raw = payload?.jurisdictions;
  if (!Array.isArray(raw)) return [];
  return raw.filter(
    (item): item is JwtJurisdiction =>
      typeof item === 'object' && item !== null && 'scope_level' in item,
  );
}

export function isNationalScopeLevel(scopeLevel: string): boolean {
  const normalized = scopeLevel.toUpperCase();
  return normalized === 'ALL' || normalized === 'NATIONAL';
}
