import { ApiError } from '@/shared/api/types';
import { apiErrorMessage } from '@/shared/api/apiError';
import type { DutyShiftRole } from '@/features/internal/api/dutyShiftApi';

const ROLE_LABELS: Record<DutyShiftRole, string> = {
  DUTY_OFFICER: 'Cảnh sát trực ban',
  INVESTIGATOR: 'Điều tra viên',
};

const DUTY_SHIFT_ERROR_MESSAGES: Record<string, string> = {
  overlap: 'Cán bộ đã có ca trực trùng thời gian.',
  not_in_unit: 'Cán bộ không thuộc đơn vị được chọn.',
  referenced_by_audit: 'Không thể xóa ca trực đã được ghi nhận trong lịch sử điều phối.',
  invalid_time_range: 'Thời gian kết thúc phải sau thời gian bắt đầu.',
  invalid: 'Vai trò ca trực không hợp lệ.',
};

export function dutyShiftRoleLabel(role: string): string {
  if (role in ROLE_LABELS) {
    return ROLE_LABELS[role as DutyShiftRole];
  }
  return role;
}

export function dutyShiftErrorMessage(err: unknown, fallback: string): string {
  if (err instanceof ApiError) {
    for (const item of err.problem.errors ?? []) {
      if (item.code && DUTY_SHIFT_ERROR_MESSAGES[item.code]) {
        return DUTY_SHIFT_ERROR_MESSAGES[item.code];
      }
    }
    return apiErrorMessage(err, fallback);
  }
  return fallback;
}

export function startOfWeekMonday(date: Date): Date {
  const start = new Date(date);
  const day = start.getDay();
  const diff = day === 0 ? -6 : 1 - day;
  start.setDate(start.getDate() + diff);
  start.setHours(0, 0, 0, 0);
  return start;
}

export function weekRangeFromAnchor(anchor: Date): { from: string; to: string } {
  const start = startOfWeekMonday(anchor);
  const end = new Date(start);
  end.setDate(end.getDate() + 7);
  return { from: start.toISOString(), to: end.toISOString() };
}

export function formatWeekLabel(anchor: Date): string {
  const start = startOfWeekMonday(anchor);
  const end = new Date(start);
  end.setDate(end.getDate() + 6);
  const fmt = (d: Date) =>
    d.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' });
  return `${fmt(start)} – ${fmt(end)}`;
}

export function weekDayDates(anchor: Date): Date[] {
  const start = startOfWeekMonday(anchor);
  return Array.from({ length: 7 }, (_, index) => {
    const day = new Date(start);
    day.setDate(day.getDate() + index);
    return day;
  });
}

export function shiftCalendarDayKey(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function formatShiftClockRange(startsAt: string, endsAt: string): string {
  const fmt = (iso: string) => {
    const d = new Date(iso);
    return d.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit', hour12: false });
  };
  return `${fmt(startsAt)} – ${fmt(endsAt)}`;
}

export function startOfCalendarDay(date: Date): Date {
  const d = new Date(date);
  d.setHours(0, 0, 0, 0);
  return d;
}

export function endOfCalendarDay(date: Date): Date {
  const d = new Date(date);
  d.setHours(23, 59, 59, 999);
  return d;
}

export function shiftOverlapsDay(startsAt: string, endsAt: string, day: Date): boolean {
  const start = new Date(startsAt).getTime();
  const end = new Date(endsAt).getTime();
  const dayStart = startOfCalendarDay(day).getTime();
  const dayEnd = endOfCalendarDay(day).getTime();
  return start < dayEnd && end > dayStart;
}

export function shiftDurationHoursOnDay(startsAt: string, endsAt: string, day: Date): number {
  const start = Math.max(new Date(startsAt).getTime(), startOfCalendarDay(day).getTime());
  const end = Math.min(new Date(endsAt).getTime(), endOfCalendarDay(day).getTime() + 1);
  return Math.max(0, (end - start) / (1000 * 60 * 60));
}

export function formatShiftClockRangeForDay(startsAt: string, endsAt: string, day: Date): string {
  const dayStart = startOfCalendarDay(day).getTime();
  const dayEnd = dayStart + 24 * 60 * 60 * 1000;
  const shiftStart = new Date(startsAt).getTime();
  const shiftEnd = new Date(endsAt).getTime();
  const visibleStart = Math.max(shiftStart, dayStart);
  const visibleEnd = Math.min(shiftEnd, dayEnd);

  if (visibleEnd <= visibleStart) return '—';

  const spansFullDay = shiftStart <= dayStart && shiftEnd >= dayEnd;
  if (spansFullDay) return 'Cả ngày';

  const fmt = (ms: number) =>
    new Date(ms).toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit', hour12: false });
  return `${fmt(visibleStart)} – ${fmt(visibleEnd)}`;
}

export function formatShiftDurationLabelOnDay(startsAt: string, endsAt: string, day: Date): string {
  const hours = shiftDurationHoursOnDay(startsAt, endsAt, day);
  const rounded = Math.round(hours * 10) / 10;
  return `${Number.isInteger(rounded) ? rounded : rounded.toFixed(1)}h`;
}

export function formatHoursLabel(hours: number): string {
  const rounded = Math.round(hours * 10) / 10;
  const value = Number.isInteger(rounded) ? String(rounded) : rounded.toFixed(1);
  return `${value} giờ`;
}

export function shiftDurationHours(startsAt: string, endsAt: string): number {
  const ms = new Date(endsAt).getTime() - new Date(startsAt).getTime();
  return Math.max(0, ms / (1000 * 60 * 60));
}

export function formatShiftDurationLabel(startsAt: string, endsAt: string): string {
  const hours = shiftDurationHours(startsAt, endsAt);
  const rounded = Math.round(hours * 10) / 10;
  return `${Number.isInteger(rounded) ? rounded : rounded.toFixed(1)}h`;
}

export type ShiftRoleCardStyle = { bg: string; border: string; text: string; accent: string };

export function shiftRoleCardStyle(role: string): ShiftRoleCardStyle {
  if (role === 'INVESTIGATOR') {
    return {
      bg: 'bg-muted/30',
      border: 'border-border/80 border-l-[3px] border-l-amber-500/60',
      text: 'text-foreground',
      accent: 'text-amber-700/80',
    };
  }
  return {
    bg: 'bg-muted/30',
    border: 'border-border/80 border-l-[3px] border-l-sky-600/60',
    text: 'text-foreground',
    accent: 'text-sky-700/80',
  };
}

export function formatDayHeader(date: Date, today = new Date()): { weekday: string; dayNum: string; isToday: boolean } {
  const isToday = shiftCalendarDayKey(date) === shiftCalendarDayKey(today);
  return {
    weekday: date.toLocaleDateString('vi-VN', { weekday: 'short' }),
    dayNum: String(date.getDate()),
    isToday,
  };
}

export function toDatetimeLocalValue(iso: string): string {
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function fromDatetimeLocalValue(value: string): string {
  return new Date(value).toISOString();
}
