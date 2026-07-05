import { useMemo } from 'react';
import { Search } from 'lucide-react';

import type { DutyShift, DutyShiftRole } from '@/features/internal/api/dutyShiftApi';
import {
  dutyShiftRoleLabel,
  formatDayHeader,
  formatHoursLabel,
  formatShiftClockRangeForDay,
  formatShiftDurationLabelOnDay,
  formatWeekLabel,
  shiftCalendarDayKey,
  shiftDurationHoursOnDay,
  shiftOverlapsDay,
  weekDayDates,
} from '@/features/internal/dutyShiftUi';
import { UserAvatar } from '@/shared/components/UserAvatar';
import { AppSearchField, AppSelect } from '@/shared/components/app';
import {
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
} from '@/components/ui/week-calendar';
import { WeekNavigator } from '@/components/ui/week-navigator';

const COPY = {
  weekPrev: 'Tuần trước',
  weekNext: 'Tuần sau',
  searchOfficer: 'Tìm cán bộ…',
  filterRole: 'Vai trò',
  filterAll: 'Tất cả',
  emptyWeek: 'Không có ca trực trong tuần này.',
  addShift: 'Thêm ca',
  activeNow: 'Đang trực',
  openCases: 'vụ',
} as const;

type RoleFilter = '' | DutyShiftRole;

type OfficerRow = {
  userId: string;
  displayName: string;
  weeklyHours: number;
  shiftsByDay: Map<string, DutyShift[]>;
};

export type DutyShiftWeekCalendarProps = {
  shifts: DutyShift[];
  weekAnchor: Date;
  onWeekChange: (anchor: Date) => void;
  officerSearch: string;
  onOfficerSearchChange: (value: string) => void;
  roleFilter: RoleFilter;
  onRoleFilterChange: (value: RoleFilter) => void;
  canManage?: boolean;
  onShiftClick?: (shift: DutyShift) => void;
  onAddShift?: (day: Date, officerUserId?: string) => void;
  loading?: boolean;
  refreshing?: boolean;
};

function buildOfficerRows(shifts: DutyShift[], weekDays: Date[]): OfficerRow[] {
  const byOfficer = new Map<string, OfficerRow>();

  for (const shift of shifts) {
    for (const day of weekDays) {
      if (!shiftOverlapsDay(shift.startsAt, shift.endsAt, day)) continue;

      const dayKey = shiftCalendarDayKey(day);
      let row = byOfficer.get(shift.userId);
      if (!row) {
        row = {
          userId: shift.userId,
          displayName: shift.officerDisplayName,
          weeklyHours: 0,
          shiftsByDay: new Map(),
        };
        byOfficer.set(shift.userId, row);
      }

      row.weeklyHours += shiftDurationHoursOnDay(shift.startsAt, shift.endsAt, day);
      const bucket = row.shiftsByDay.get(dayKey) ?? [];
      if (!bucket.some((existing) => existing.id === shift.id)) {
        bucket.push(shift);
      }
      row.shiftsByDay.set(dayKey, bucket);
    }
  }

  return Array.from(byOfficer.values()).sort((a, b) =>
    a.displayName.localeCompare(b.displayName, 'vi'),
  );
}

function shiftEventAccent(role: string): 'sky' | 'amber' {
  return role === 'INVESTIGATOR' ? 'amber' : 'sky';
}

function shiftEventSubtitleClass(role: string): string {
  return role === 'INVESTIGATOR' ? 'text-amber-700/80' : 'text-sky-700/80';
}

export function DutyShiftWeekCalendar({
  shifts,
  weekAnchor,
  onWeekChange,
  officerSearch,
  onOfficerSearchChange,
  roleFilter,
  onRoleFilterChange,
  canManage = false,
  onShiftClick,
  onAddShift,
  loading = false,
  refreshing = false,
}: DutyShiftWeekCalendarProps) {
  const weekDays = useMemo(() => weekDayDates(weekAnchor), [weekAnchor]);
  const today = useMemo(() => new Date(), [weekAnchor]);

  const filteredShifts = useMemo(() => {
    const q = officerSearch.trim().toLowerCase();
    return shifts.filter((shift) => {
      if (q && !shift.officerDisplayName.toLowerCase().includes(q)) return false;
      if (roleFilter && shift.roleOnDuty !== roleFilter) return false;
      return true;
    });
  }, [shifts, officerSearch, roleFilter]);

  const officerRows = useMemo(
    () => buildOfficerRows(filteredShifts, weekDays),
    [filteredShifts, weekDays],
  );

  const roleOptions = [
    { value: 'all', label: COPY.filterAll },
    { value: 'DUTY_OFFICER', label: dutyShiftRoleLabel('DUTY_OFFICER') },
    { value: 'INVESTIGATOR', label: dutyShiftRoleLabel('INVESTIGATOR') },
  ];

  return (
    <WeekCalendar className={refreshing ? 'opacity-70' : undefined}>
      <WeekCalendarToolbar>
        <WeekNavigator
          label={formatWeekLabel(weekAnchor)}
          previousLabel={COPY.weekPrev}
          nextLabel={COPY.weekNext}
          onPrevious={() => {
            const prev = new Date(weekAnchor);
            prev.setDate(prev.getDate() - 7);
            onWeekChange(prev);
          }}
          onNext={() => {
            const next = new Date(weekAnchor);
            next.setDate(next.getDate() + 7);
            onWeekChange(next);
          }}
        />

        <div className="flex flex-wrap items-center gap-2">
          <div className="relative min-w-[180px]">
            <AppSearchField
              value={officerSearch}
              onChange={(e) => onOfficerSearchChange(e.target.value)}
              placeholder={COPY.searchOfficer}
              icon={<Search className="h-3.5 w-3.5" />}
              sx={{
                '& .MuiOutlinedInput-root': {
                  backgroundColor: 'background.default',
                },
              }}
            />
          </div>
          <div className="w-[160px]">
            <AppSelect
            value={roleFilter || 'all'}
              onChange={(v) => onRoleFilterChange(v === 'all' ? '' : (v as DutyShiftRole))}
              options={roleOptions}
              placeholder={COPY.filterRole}
            />
          </div>
        </div>
      </WeekCalendarToolbar>

      <WeekCalendarViewport>
        <WeekCalendarGrid>
          <WeekCalendarHeader>
            <WeekCalendarCorner />
            {weekDays.map((day) => {
              const header = formatDayHeader(day, today);
              return (
                <WeekCalendarDayHead key={shiftCalendarDayKey(day)} isToday={header.isToday}>
                  {header.weekday} {header.dayNum}
                </WeekCalendarDayHead>
              );
            })}
          </WeekCalendarHeader>

          <WeekCalendarBody>
            {loading ? (
              <WeekCalendarSkeleton />
            ) : officerRows.length === 0 ? (
              <WeekCalendarEmpty>{COPY.emptyWeek}</WeekCalendarEmpty>
            ) : (
              officerRows.map((row) => (
                <WeekCalendarRow key={row.userId}>
                  <WeekCalendarSidebar>
                    <UserAvatar name={row.displayName} size="sm" />
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-sm font-semibold text-foreground">
                        {row.displayName}
                      </p>
                      <p className="text-[10px] text-muted-foreground">
                        {formatHoursLabel(row.weeklyHours)}/tuần
                      </p>
                    </div>
                  </WeekCalendarSidebar>

                  {weekDays.map((day) => {
                    const dayKey = shiftCalendarDayKey(day);
                    const dayShifts = row.shiftsByDay.get(dayKey) ?? [];

                    return (
                      <WeekCalendarCell key={dayKey}>
                        {dayShifts.map((shift) => (
                          <WeekCalendarEvent
                            key={`${shift.id}-${dayKey}`}
                            accent={shiftEventAccent(shift.roleOnDuty)}
                            interactive={canManage}
                            active={shift.activeNow}
                            onClick={canManage ? () => onShiftClick?.(shift) : undefined}
                          >
                            <div className="flex items-start justify-between gap-1">
                              <span className="text-[11px] font-bold leading-tight">
                                {formatShiftClockRangeForDay(shift.startsAt, shift.endsAt, day)}
                              </span>
                              <span
                                className={`shrink-0 text-[10px] font-medium ${shiftEventSubtitleClass(shift.roleOnDuty)}`}
                              >
                                {formatShiftDurationLabelOnDay(shift.startsAt, shift.endsAt, day)}
                              </span>
                            </div>
                            <p
                              className={`mt-0.5 truncate text-[10px] ${shiftEventSubtitleClass(shift.roleOnDuty)}`}
                            >
                              {dutyShiftRoleLabel(shift.roleOnDuty)}
                            </p>
                            {(shift.activeNow || shift.openCaseCount > 0) && (
                              <div className="mt-1 flex flex-wrap gap-1">
                                {shift.activeNow && (
                                  <span className="rounded bg-emerald-500/10 px-1 py-0.5 text-[9px] font-medium text-emerald-700/90">
                                    {COPY.activeNow}
                                  </span>
                                )}
                                {shift.openCaseCount > 0 && (
                                  <span className="rounded bg-background/60 px-1 py-0.5 text-[9px] font-medium text-muted-foreground">
                                    {shift.openCaseCount} {COPY.openCases}
                                  </span>
                                )}
                              </div>
                            )}
                          </WeekCalendarEvent>
                        ))}
                        {canManage && onAddShift && (
                          <WeekCalendarCellAdd
                            aria-label={COPY.addShift}
                            onClick={() => onAddShift(day, row.userId)}
                          />
                        )}
                      </WeekCalendarCell>
                    );
                  })}
                </WeekCalendarRow>
              ))
            )}
          </WeekCalendarBody>
        </WeekCalendarGrid>
      </WeekCalendarViewport>
    </WeekCalendar>
  );
}
