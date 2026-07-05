import type { UserProfile } from '@/shared/api/types';

const INTERNAL_ROLES = [
  'DUTY_OFFICER',
  'INVESTIGATOR',
  'COMMANDER',
  'ADMIN',
  'DISPATCHER',
] as const;

const CITIZEN_ROUTE_PREFIXES = ['/', '/my-reports', '/report'];

export function isCitizenUser(user: UserProfile): boolean {
  if (user.accountType === 'internal') {
    return false;
  }
  if (user.permissions?.includes('report_case:read')) {
    return false;
  }
  if (user.roles?.some((role) => INTERNAL_ROLES.includes(role as (typeof INTERNAL_ROLES)[number]))) {
    return false;
  }
  return true;
}

export function isCitizenRoute(path: string): boolean {
  if (path === '/') {
    return true;
  }
  return CITIZEN_ROUTE_PREFIXES.some(
    (prefix) => prefix !== '/' && (path === prefix || path.startsWith(`${prefix}/`)),
  );
}

export function resolvePostLoginRoute(user: UserProfile): string {
  if (user.permissions?.includes('crime_category:manage')) {
    return '/admin/categories';
  }
  if (!isCitizenUser(user)) {
    if (user.roles?.includes('COMMANDER') || user.permissions?.includes('dashboard:read')) {
      return '/internal/dashboard';
    }
    return '/internal/cases';
  }
  return '/';
}

export function resolveLoginDestination(
  user: UserProfile,
  returnUrl: string | null,
  isSafeReturnUrl: (url: string) => boolean,
): string {
  const defaultRoute = resolvePostLoginRoute(user);
  if (!returnUrl || !isSafeReturnUrl(returnUrl)) {
    return defaultRoute;
  }
  if (!isCitizenUser(user) && isCitizenRoute(returnUrl)) {
    return defaultRoute;
  }
  return returnUrl;
}
