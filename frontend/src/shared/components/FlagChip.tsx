import { cn } from '@/lib/utils';

export type FlagChipVariant = 'danger' | 'warning' | 'muted' | 'accent';

const VARIANT_CLASSES: Record<FlagChipVariant, string> = {
  danger: 'text-destructive font-bold',
  warning: 'text-warning font-medium',
  muted: 'text-ink-secondary font-medium',
  accent: 'text-accent font-medium',
};

type FlagChipProps = {
  children: React.ReactNode;
  variant?: FlagChipVariant;
  dot?: boolean;
  className?: string;
};

export function FlagChip({ children, variant = 'muted', dot, className }: FlagChipProps) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1 text-[10.5px] whitespace-nowrap',
        VARIANT_CLASSES[variant],
        className,
      )}
    >
      {dot && (
        <span className="inline-block h-1.5 w-1.5 rounded-full bg-destructive" aria-hidden />
      )}
      {children}
    </span>
  );
}
