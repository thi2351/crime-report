import { cn } from '@/lib/utils';

type CaseCodeProps = {
  children: React.ReactNode;
  className?: string;
};

export function CaseCode({ children, className }: CaseCodeProps) {
  return (
    <span className={cn('font-mono-case text-[11px] text-ink-secondary', className)}>
      {children}
    </span>
  );
}
