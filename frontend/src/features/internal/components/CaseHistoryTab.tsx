import type { InternalCaseDetail } from '@/features/internal/api/internalCaseApi';
import { formatInternalDate } from '@/features/internal/internalCaseUi';
import { caseEventIcon, formatDetailValue } from '@/features/internal/caseEventViewUi';
import { SectionLabel } from '@/shared/components/SectionLabel';

const COPY = {
  empty: 'Chưa có lịch sử hoạt động.',
  title: 'Lịch sử hồ sơ',
} as const;

export function CaseHistoryTab({ detail }: { detail: InternalCaseDetail }) {
  if (detail.activityLog.length === 0) {
    return (
      <div className="rounded-lg border border-border bg-card p-8 text-center">
        <p className="text-sm text-muted-foreground">{COPY.empty}</p>
      </div>
    );
  }

  return (
    <section className="rounded-lg border border-border bg-card p-4">
      <SectionLabel>{COPY.title}</SectionLabel>
      <ul className="space-y-0">
        {detail.activityLog.map((entry, i) => (
          <li
            key={`${entry.createdAt}-${entry.eventType}-${entry.id ?? i}`}
            className="flex gap-2.5 pb-3.5 last:pb-0"
          >
            <div className="flex flex-col items-center">
              <span className="mt-0.5 text-xs leading-none text-primary" aria-hidden>
                {caseEventIcon(entry.icon)}
              </span>
              {i < detail.activityLog.length - 1 && (
                <span className="mt-1 w-px flex-1 bg-border" />
              )}
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-xs font-semibold text-foreground">{entry.title}</p>
              <p className="text-xs text-foreground/80">{entry.description}</p>
              {entry.details.length > 0 && (
                <ul className="mt-1 space-y-0.5">
                  {entry.details.map((item) => (
                    <li key={item.label} className="text-[10.5px] text-muted-foreground">
                      {item.label}: {formatDetailValue(item.value)}
                    </li>
                  ))}
                </ul>
              )}
              <p className="mt-0.5 text-[10.5px] text-muted-foreground">
                {entry.actorName} · {entry.actorRole}
              </p>
              <p className="text-[10.5px] text-muted-foreground">
                {formatInternalDate(entry.createdAt)}
              </p>
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}
