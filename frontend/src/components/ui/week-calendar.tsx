import * as React from 'react';
import { cva, type VariantProps } from 'class-variance-authority';
import { Plus } from 'lucide-react';

import { cn } from '@/lib/utils';
import { Skeleton } from '@/components/ui/skeleton';

const WEEK_CALENDAR_ROW =
  'grid grid-cols-[220px_repeat(7,minmax(110px,1fr))]';

const weekCalendarEventVariants = cva(
  'mb-1 w-full rounded border bg-muted/30 px-2 py-1.5 text-left last:mb-0',
  {
    variants: {
      accent: {
        sky: 'border-border/80 border-l-[3px] border-l-sky-600/60 text-foreground',
        amber: 'border-border/80 border-l-[3px] border-l-amber-500/60 text-foreground',
        neutral: 'border-border text-foreground',
      },
      interactive: {
        true: 'cursor-pointer hover:bg-muted/50',
        false: '',
      },
      active: {
        true: 'ring-1 ring-emerald-500/40',
        false: '',
      },
    },
    defaultVariants: {
      accent: 'neutral',
      interactive: false,
      active: false,
    },
  },
);

function WeekCalendar({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="week-calendar"
      className={cn('overflow-hidden rounded-xl border border-border bg-card', className)}
      {...props}
    />
  );
}

function WeekCalendarToolbar({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="week-calendar-toolbar"
      className={cn(
        'flex flex-wrap items-center justify-between gap-3 border-b border-border bg-muted/40 px-4 py-3',
        className,
      )}
      {...props}
    />
  );
}

function WeekCalendarViewport({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="week-calendar-viewport"
      className={cn('overflow-x-auto', className)}
      {...props}
    />
  );
}

function WeekCalendarGrid({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="week-calendar-grid"
      className={cn('min-w-[960px]', className)}
      {...props}
    />
  );
}

function WeekCalendarHeader({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="week-calendar-header"
      className={cn(`${WEEK_CALENDAR_ROW} border-b border-border bg-muted/30`, className)}
      {...props}
    />
  );
}

function WeekCalendarCorner({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="week-calendar-corner"
      className={cn('border-r border-border px-3 py-2', className)}
      {...props}
    />
  );
}

type WeekCalendarDayHeadProps = React.ComponentProps<'div'> & {
  isToday?: boolean;
};

function WeekCalendarDayHead({ isToday = false, className, children, ...props }: WeekCalendarDayHeadProps) {
  return (
    <div
      data-slot="week-calendar-day-head"
      className={cn('border-r border-border px-2 py-2.5 text-center last:border-r-0', className)}
      {...props}
    >
      <p
        className={cn(
          'text-[11px] font-bold uppercase tracking-wide',
          isToday
            ? 'border-b-2 border-primary pb-0.5 text-primary'
            : 'text-muted-foreground',
        )}
      >
        {children}
      </p>
    </div>
  );
}

function WeekCalendarBody({ className, ...props }: React.ComponentProps<'div'>) {
  return <div data-slot="week-calendar-body" className={cn(className)} {...props} />;
}

function WeekCalendarRow({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="week-calendar-row"
      className={cn(`${WEEK_CALENDAR_ROW} border-b border-border last:border-b-0`, className)}
      {...props}
    />
  );
}

function WeekCalendarSidebar({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="week-calendar-sidebar"
      className={cn('flex items-center gap-2.5 border-r border-border px-3 py-3', className)}
      {...props}
    />
  );
}

function WeekCalendarCell({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="week-calendar-cell"
      className={cn(
        'group relative min-h-[88px] border-r border-border p-1.5 last:border-r-0',
        className,
      )}
      {...props}
    />
  );
}

type WeekCalendarCellAddProps = React.ComponentProps<'button'>;

function WeekCalendarCellAdd({ className, children, ...props }: WeekCalendarCellAddProps) {
  return (
    <button
      type="button"
      data-slot="week-calendar-cell-add"
      className={cn(
        'mt-1 flex h-7 w-full items-center justify-center rounded border border-dashed border-border/80 text-muted-foreground opacity-0 transition-opacity hover:border-primary/40 hover:text-primary group-hover:opacity-100',
        className,
      )}
      {...props}
    >
      {children ?? <Plus className="h-3.5 w-3.5" />}
    </button>
  );
}

function WeekCalendarEmpty({ className, ...props }: React.ComponentProps<'p'>) {
  return (
    <p
      data-slot="week-calendar-empty"
      className={cn('px-4 py-12 text-center text-sm text-muted-foreground', className)}
      {...props}
    />
  );
}

type WeekCalendarEventProps = VariantProps<typeof weekCalendarEventVariants> & {
  className?: string;
  children?: React.ReactNode;
  onClick?: () => void;
};

function WeekCalendarEvent({
  accent,
  interactive,
  active,
  className,
  children,
  onClick,
}: WeekCalendarEventProps) {
  const classNames = cn(weekCalendarEventVariants({ accent, interactive, active }), className);

  if (interactive) {
    return (
      <button
        type="button"
        data-slot="week-calendar-event"
        className={classNames}
        onClick={onClick}
      >
        {children}
      </button>
    );
  }

  return (
    <div data-slot="week-calendar-event" className={classNames}>
      {children}
    </div>
  );
}

type WeekCalendarSkeletonProps = React.ComponentProps<'div'> & {
  rowCount?: number;
  dayCount?: number;
};

function WeekCalendarSkeleton({
  rowCount = 4,
  dayCount = 7,
  className,
  ...props
}: WeekCalendarSkeletonProps) {
  return (
    <div data-slot="week-calendar-skeleton" className={cn('space-y-0', className)} {...props}>
      {Array.from({ length: rowCount }).map((_, rowIndex) => (
        <div key={rowIndex} className={`${WEEK_CALENDAR_ROW} border-b border-border`}>
          <div className="border-r border-border px-3 py-4">
            <Skeleton className="h-8" />
          </div>
          {Array.from({ length: dayCount }).map((__, dayIndex) => (
            <div
              key={dayIndex}
              className="border-r border-border p-2 last:border-r-0"
            >
              <Skeleton className="h-14" />
            </div>
          ))}
        </div>
      ))}
    </div>
  );
}

export {
  WeekCalendar,
  WeekCalendarBody,
  WeekCalendarCell,
  WeekCalendarCellAdd,
  WeekCalendarCorner,
  WeekCalendarDayHead,
  WeekCalendarEmpty,
  WeekCalendarEvent,
  WeekCalendarGrid,
  WeekCalendarHeader,
  WeekCalendarRow,
  WeekCalendarSidebar,
  WeekCalendarSkeleton,
  WeekCalendarToolbar,
  WeekCalendarViewport,
};
