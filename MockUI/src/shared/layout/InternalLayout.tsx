import { Outlet } from 'react-router-dom';

import { AppShell } from '@/shared/layout/AppShell';

export function InternalLayout() {
  return (
    <AppShell>
      <Outlet />
    </AppShell>
  );
}
