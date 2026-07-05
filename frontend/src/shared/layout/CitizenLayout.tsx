import { Outlet } from 'react-router-dom';

import { CitizenShell } from '@/shared/layout/CitizenShell';
import { RequireCitizen } from '@/shared/components/RequireCitizen';

export function CitizenLayout() {
  return (
    <RequireCitizen>
      <CitizenShell>
        <Outlet />
      </CitizenShell>
    </RequireCitizen>
  );
}
