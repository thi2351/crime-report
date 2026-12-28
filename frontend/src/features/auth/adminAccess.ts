import type { UserProfile } from '@/shared/api/types';

type AccessUser = Pick<UserProfile, 'roles' | 'permissions'> | null;

/** Role only. Use where a user who merely manages categories must not get administrator content. */
export function hasAdminRole(user: AccessUser): boolean {
  return user?.roles?.includes('ADMIN') ?? false;
}

/** Administrator layout and scope: the ADMIN role or the category management permission. */
export function hasAdminAccess(user: AccessUser): boolean {
  return hasAdminRole(user) || (user?.permissions?.includes('crime_category:manage') ?? false);
}
