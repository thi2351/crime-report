import { Outlet } from 'react-router-dom';

import { AppShell } from '@/shared/layout/AppShell';

export function CitizenLayout() {
  return (
    <AppShell>
      <Outlet />
    </AppShell>
  );
}
