import { Outlet } from 'react-router-dom';

import { CitizenShell } from '@/shared/layout/CitizenShell';

export function CitizenLayout() {
  return (
    <CitizenShell>
      <Outlet />
    </CitizenShell>
  );
}
