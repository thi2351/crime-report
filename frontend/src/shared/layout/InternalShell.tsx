import { useState } from 'react';

import { InternalMobileBar, InternalSidebar } from '@/shared/layout/InternalSidebar';

type InternalShellProps = {
  children: React.ReactNode;
  variant?: 'internal' | 'admin';
};

export function InternalShell({ children, variant = 'internal' }: InternalShellProps) {
  const [mobileOpen, setMobileOpen] = useState(false);

  return (
    <div className="flex min-h-screen bg-canvas">
      <InternalSidebar
        variant={variant}
        mobileOpen={mobileOpen}
        onMobileClose={() => setMobileOpen(false)}
      />
      <div className="flex min-w-0 flex-1 flex-col">
        <InternalMobileBar onOpen={() => setMobileOpen(true)} />
        <main className="flex-1 overflow-y-auto">{children}</main>
      </div>
    </div>
  );
}
