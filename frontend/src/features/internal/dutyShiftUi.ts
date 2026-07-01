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

export function toDatetimeLocalValue(iso: string): string {
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function fromDatetimeLocalValue(value: string): string {
  return new Date(value).toISOString();
}
