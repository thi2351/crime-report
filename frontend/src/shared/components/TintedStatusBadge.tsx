import { AppStatusBadge } from '@/shared/components/app';

export type TintedBadge = { color: string; bg: string; label: string };

type TintedStatusBadgeProps = {
  badge: TintedBadge;
  /** Smaller inline badge used in the citizen lists. */
  compact?: boolean;
};

export function TintedStatusBadge({ badge, compact = false }: TintedStatusBadgeProps) {
  if (compact) {
    return (
      <span
        className="inline-flex h-[17px] items-center rounded px-1.5 text-[10.5px] font-semibold whitespace-nowrap"
        style={{ color: badge.color, backgroundColor: badge.bg }}
      >
        {badge.label}
      </span>
    );
  }
  return <AppStatusBadge label={badge.label} color={badge.color} backgroundColor={badge.bg} />;
}
