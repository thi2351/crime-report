import { Outlet } from 'react-router-dom';

import { InternalShell } from '@/shared/layout/InternalShell';

export function AdminLayout() {
  return (
    <InternalShell variant="admin">
      <Outlet />
    </InternalShell>
  );
}
