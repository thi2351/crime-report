import { Outlet } from 'react-router-dom';

import { hasAdminAccess } from '@/features/auth/adminAccess';
import { getStoredUser } from '@/features/auth/authStorage';
import { InternalShell } from '@/shared/layout/InternalShell';

export function InternalLayout() {
  return (
    <InternalShell variant={hasAdminAccess(getStoredUser()) ? 'admin' : 'internal'}>
      <Outlet />
    </InternalShell>
  );
}
