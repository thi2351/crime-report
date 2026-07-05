import type { LucideIcon } from 'lucide-react';
import {
  ArrowRightLeft,
  Clock,
  FileText,
  GitBranch,
  History,
  Paperclip,
  Send,
  UserPlus,
  Users,
} from 'lucide-react';

import type { InternalCaseDetail } from '@/features/internal/api/internalCaseApi';
import {
  type ActivityLogKind,
  type ActivityLogLine,
  buildInternalActivityLog,
  splitActivitySentence,
} from '@/features/internal/caseEventViewUi';
import { formatInternalDate } from '@/features/internal/internalCaseUi';
import { cn } from '@/lib/utils';

const COPY = {
  empty: 'Chưa có lịch sử hoạt động.',
  title: 'Lịch sử hồ sơ',
  reasonLabel: 'Lý do',
  viewPriorVersion: 'Xem phiên bản trước',
} as const;

const KIND_STYLES: Record<
  ActivityLogKind,
  { icon: LucideIcon; ring: string; iconColor: string; bg: string }
> = {
  submitted: {
    icon: Send,
    ring: 'border-primary/15',
    iconColor: 'text-primary',
    bg: 'bg-primary/[0.06]',
  },
  status: {
    icon: ArrowRightLeft,
    ring: 'border-blue-200',
    iconColor: 'text-blue-700',
    bg: 'bg-blue-50',
  },
  transfer: {
    icon: GitBranch,
    ring: 'border-violet-200',
    iconColor: 'text-violet-700',
    bg: 'bg-violet-50',
  },
  routing: {
    icon: GitBranch,
    ring: 'border-orange-200',
    iconColor: 'text-orange-700',
    bg: 'bg-orange-50',
  },
  assignment: {
    icon: UserPlus,
    ring: 'border-emerald-200',
    iconColor: 'text-emerald-700',
    bg: 'bg-emerald-50',
  },
  evidence: {
    icon: Paperclip,
    ring: 'border-border',
    iconColor: 'text-ink-secondary',
    bg: 'bg-canvas',
  },
  note: {
    icon: FileText,
    ring: 'border-border',
    iconColor: 'text-ink-secondary',
    bg: 'bg-canvas',
  },
  staff: {
    icon: Users,
    ring: 'border-border',
    iconColor: 'text-ink-secondary',
    bg: 'bg-canvas',
  },
  other: {
    icon: FileText,
    ring: 'border-border',
    iconColor: 'text-muted-foreground',
    bg: 'bg-canvas',
  },
};

function ActivityEntry({
  line,
  isLast,
  onViewNoteVersion,
}: {
  line: ActivityLogLine;
  isLast: boolean;
  onViewNoteVersion?: (noteId: string, version: number) => void;
}) {
  const style = KIND_STYLES[line.kind];
  const Icon = style.icon;
  const { actor, action } = splitActivitySentence(line.sentence);

  return (
    <li className="relative flex gap-3">
      <div className="flex w-8 shrink-0 flex-col items-center">
        <div
          className={cn(
            'relative z-10 flex h-8 w-8 items-center justify-center rounded-full border shadow-sm',
            style.ring,
            style.bg,
          )}
        >
          <Icon className={cn('h-3.5 w-3.5', style.iconColor)} aria-hidden />
        </div>
        {!isLast && <span className="mt-1 w-px flex-1 bg-border/80" aria-hidden />}
      </div>

      <article
        className={cn(
          'mb-4 min-w-0 flex-1 rounded-lg border border-row-divider bg-card px-3.5 py-3 shadow-[0_1px_0_rgba(20,18,16,0.03)]',
          isLast && 'mb-0',
        )}
      >
        <p className="text-[13px] leading-relaxed text-foreground">
          {actor ? (
            <>
              <span className="font-semibold text-primary">{actor}</span>
              {' '}
              <span className="text-foreground/90">{action}</span>
            </>
          ) : (
            line.sentence
          )}
        </p>

        {line.reason ? (
          <div className="mt-2.5 flex gap-2 rounded-md border border-accent/15 bg-[#FBF6EE] px-2.5 py-2">
            <span className="shrink-0 pt-px text-[10px] font-semibold uppercase tracking-wider text-accent">
              {COPY.reasonLabel}
            </span>
            <p className="text-[11.5px] leading-snug text-amber-950/85">{line.reason}</p>
          </div>
        ) : null}

        {line.noteVersionLink && onViewNoteVersion ? (
          <button
            type="button"
            onClick={() =>
              onViewNoteVersion(line.noteVersionLink!.noteId, line.noteVersionLink!.version)
            }
            className="mt-2 text-[11.5px] text-primary hover:underline"
          >
            {COPY.viewPriorVersion}
          </button>
        ) : null}

        <div className="mt-2.5 flex items-center gap-1.5 text-[10.5px] tabular-nums text-muted-foreground">
          <Clock className="h-3 w-3 shrink-0 opacity-70" aria-hidden />
          <time dateTime={line.createdAt}>{formatInternalDate(line.createdAt)}</time>
        </div>
      </article>
    </li>
  );
}

export function CaseHistoryTab({
  detail,
  onViewNoteVersion,
}: {
  detail: InternalCaseDetail;
  onViewNoteVersion?: (noteId: string, version: number) => void;
}) {
  const lines = buildInternalActivityLog(detail.activityLog);

  if (lines.length === 0) {
    return (
      <div className="flex flex-col items-center justify-center rounded-lg border border-dashed border-border bg-card px-6 py-12 text-center">
        <History className="mb-3 h-9 w-9 text-muted-foreground/35" aria-hidden />
        <p className="text-sm text-muted-foreground">{COPY.empty}</p>
      </div>
    );
  }

  return (
    <section className="rounded-lg border border-border bg-card p-4 sm:p-5">
      <div className="mb-4 flex items-center gap-2">
        <History className="h-4 w-4 text-muted-foreground" aria-hidden />
        <h3 className="text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
          {COPY.title}
        </h3>
        <span className="ml-auto rounded-full bg-canvas px-2 py-0.5 text-[10px] font-medium tabular-nums text-muted-foreground">
          {lines.length} mục
        </span>
      </div>

      <ol className="m-0 list-none p-0">
        {lines.map((line, index) => (
          <ActivityEntry
            key={line.key}
            line={line}
            isLast={index === lines.length - 1}
            onViewNoteVersion={onViewNoteVersion}
          />
        ))}
      </ol>
    </section>
  );
}
