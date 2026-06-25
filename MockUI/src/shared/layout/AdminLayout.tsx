import { Outlet } from 'react-router-dom';

import { AppShell } from '@/shared/layout/AppShell';

export function AdminLayout() {
  return (
    <AppShell>
      <Outlet />
    </AppShell>
  );
}
