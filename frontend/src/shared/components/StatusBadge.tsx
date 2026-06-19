import { cn } from '@/lib/utils';

export type StatusBadgeVariant =
  | 'received'
  | 'active'
  | 'warning'
  | 'success'
  | 'closed'
  | 'gold';

type StatusBadgeProps = {
  variant: StatusBadgeVariant;
  label: string;
  className?: string;
};

const variantStyles: Record<StatusBadgeVariant, string> = {
  received: 'bg-secondary text-primary border border-border',
  active: 'bg-primary/10 text-primary border border-primary/20',
  warning: 'bg-warning/10 text-warning border border-warning/30',
  success: 'bg-success/10 text-success border border-success/30',
  closed: 'bg-muted text-muted-foreground border border-border',
  gold: 'bg-accent/10 text-accent border border-accent/30',
};

export function StatusBadge({ variant, label, className }: StatusBadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex items-center rounded px-2.5 py-0.5 text-xs font-medium',
        variantStyles[variant],
        className,
      )}
    >
      {label}
    </span>
  );
}
