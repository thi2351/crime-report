import { AppHeader } from '@/shared/layout/AppHeader';

type AppShellProps = {
  children: React.ReactNode;
};

export function AppShell({ children }: AppShellProps) {
  return (
    <div className="min-h-screen bg-secondary">
      <AppHeader />
      <main className="pt-14">{children}</main>
    </div>
  );
}
