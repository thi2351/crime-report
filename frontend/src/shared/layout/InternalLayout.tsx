import { Outlet } from 'react-router-dom';

import { InternalShell } from '@/shared/layout/InternalShell';

export function InternalLayout() {
  return (
    <InternalShell variant="internal">
      <Outlet />
    </InternalShell>
  );
}
