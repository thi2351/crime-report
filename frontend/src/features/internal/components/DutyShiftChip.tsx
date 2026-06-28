import { formatInternalDate } from '@/features/internal/internalCaseUi';
import type { DutyShiftMe } from '@/features/internal/api/internalCaseApi';

const COPY = {
  onDuty: 'Đang trực',
  offDuty: 'Ngoài ca trực',
  until: 'đến',
} as const;

export function DutyShiftChip({
  duty,
  loading,
}: {
  duty: DutyShiftMe | null;
  loading?: boolean;
}) {
  if (loading) {
    return (
      <span className="inline-flex h-6 animate-pulse items-center rounded-full bg-border px-2.5 text-[11px]" />
    );
  }

  if (!duty?.onDuty) {
    return (
      <span className="inline-flex h-6 items-center gap-1 rounded-full border border-border bg-muted px-2.5 text-[11px] font-medium text-muted-foreground">
        <span aria-hidden>⚪</span>
        {COPY.offDuty}
      </span>
    );
  }

  const unitLabel = duty.unitName ?? duty.wardCode ?? 'Đơn vị';
  const until = duty.shiftEndsAt ? formatInternalDate(duty.shiftEndsAt) : null;

  return (
    <span className="inline-flex h-6 max-w-full items-center gap-1 truncate rounded-full border border-emerald-200 bg-emerald-50 px-2.5 text-[11px] font-medium text-emerald-900">
      <span aria-hidden>🟢</span>
      <span className="truncate">
        {COPY.onDuty} · {unitLabel}
        {until ? ` · ${COPY.until} ${until}` : ''}
      </span>
    </span>
  );
}
