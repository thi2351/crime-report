import { Outlet } from 'react-router-dom';

import { getStoredUser } from '@/features/auth/authStorage';
import { InternalShell } from '@/shared/layout/InternalShell';

export function InternalLayout() {
  const u = getStoredUser();
  const isAdmin = (u?.roles?.includes('ADMIN') ?? false) || (u?.permissions?.includes('crime_category:manage') ?? false);
  return (
    <InternalShell variant={isAdmin ? 'admin' : 'internal'}>
      <Outlet />
    </InternalShell>
  );
}
