import { CitizenHeader } from '@/shared/layout/CitizenHeader';

type CitizenShellProps = {
  children: React.ReactNode;
};

export function CitizenShell({ children }: CitizenShellProps) {
  return (
    <div className="min-h-screen bg-canvas">
      <CitizenHeader />
      <main>{children}</main>
    </div>
  );
}
