import type { UserProfile } from '@/shared/api/types';

const ACCESS_TOKEN_KEY = 'accessToken';
const REFRESH_TOKEN_KEY = 'refreshToken';
const USER_KEY = 'user';

export function getAccessToken(): string | null {
  return sessionStorage.getItem(ACCESS_TOKEN_KEY);
}

export function getRefreshToken(): string | null {
  return sessionStorage.getItem(REFRESH_TOKEN_KEY);
}

export function getStoredUser(): UserProfile | null {
  const raw = sessionStorage.getItem(USER_KEY);
  if (!raw) {
    return null;
  }
  try {
    return JSON.parse(raw) as UserProfile;
  } catch {
    return null;
  }
}

export function saveSession(
  accessToken: string,
  refreshToken: string | null,
  user: UserProfile,
): void {
  sessionStorage.setItem(ACCESS_TOKEN_KEY, accessToken);
  if (refreshToken) {
    sessionStorage.setItem(REFRESH_TOKEN_KEY, refreshToken);
  } else {
    sessionStorage.removeItem(REFRESH_TOKEN_KEY);
  }
  sessionStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function clearSession(): void {
  sessionStorage.removeItem(ACCESS_TOKEN_KEY);
  sessionStorage.removeItem(REFRESH_TOKEN_KEY);
  sessionStorage.removeItem(USER_KEY);
}

export function resolvePostLoginRoute(user: UserProfile): string {
  if (user.permissions?.includes('crime_category:manage')) {
    return '/admin/categories';
  }
  if (user.roles?.includes('COMMANDER')) {
    return '/internal/dashboard';
  }
  if (
    user.roles?.some((role) =>
      ['DUTY_OFFICER', 'INVESTIGATOR'].includes(role),
    )
  ) {
    return '/internal/cases';
  }
  return '/';
}
