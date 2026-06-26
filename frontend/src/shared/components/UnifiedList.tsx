import { cn } from '@/lib/utils';

type UnifiedListProps = {
  children: React.ReactNode;
  className?: string;
};

export function UnifiedList({ children, className }: UnifiedListProps) {
  return (
    <div
      className={cn(
        'overflow-hidden rounded-lg border border-border bg-card',
        className,
      )}
    >
      {children}
    </div>
  );
}

type UnifiedListRowProps = {
  children: React.ReactNode;
  onClick?: () => void;
  className?: string;
  isLast?: boolean;
};

export function UnifiedListRow({
  children,
  onClick,
  className,
  isLast = false,
}: UnifiedListRowProps) {
  const Comp = onClick ? 'button' : 'div';
  return (
    <Comp
      type={onClick ? 'button' : undefined}
      onClick={onClick}
      className={cn(
        'flex w-full items-start gap-3 px-4 py-3.5 text-left transition-colors',
        !isLast && 'border-b border-row-divider',
        onClick && 'cursor-pointer hover:bg-row-hover',
        className,
      )}
    >
      {children}
    </Comp>
  );
}
