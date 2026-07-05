import { useState } from 'react';

import { AppShell } from '@/shared/components/app';
import { InternalMobileBar, InternalSidebar } from '@/shared/layout/InternalSidebar';

type InternalShellProps = {
  children: React.ReactNode;
  variant?: 'internal' | 'admin';
};

export function InternalShell({ children, variant = 'internal' }: InternalShellProps) {
  const [mobileOpen, setMobileOpen] = useState(false);

  return (
    <AppShell
      sidebar={
        <InternalSidebar
          variant={variant}
          mobileOpen={mobileOpen}
          onMobileClose={() => setMobileOpen(false)}
        />
      }
      mobileBar={<InternalMobileBar onOpen={() => setMobileOpen(true)} />}
    >
      {children}
    </AppShell>
  );
}
