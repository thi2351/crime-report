import type { InternalCaseStatus } from '@/features/internal/api/internalCaseApi';

const ASSIGNMENT_LABEL_SELF = 'Bạn';
const ASSIGNMENT_LABEL_UNKNOWN_OFFICER = 'Cán bộ không xác định';

const INTERNAL_STATUS_LABELS: Record<InternalCaseStatus, string> = {
  NEW: 'Mới',
  VERIFYING: 'Đang xác minh',
  WAITING_FOR_TRANSFER: 'Chờ chuyển phạm vi',
  TRANSFERRED_TO_INVESTIGATION: 'Chuyển điều tra',
  RESOLVED: 'Đã xử lý',
  SPAM: 'Spam',
};

const URGENCY_LABELS: Record<string, string> = {
  LOW: 'Thấp',
  MEDIUM: 'Trung bình',
  HIGH: 'Cao',
  CRITICAL: 'Khẩn cấp',
};

export function internalStatusLabel(status: InternalCaseStatus | string): string {
  if (status in INTERNAL_STATUS_LABELS) {
    return INTERNAL_STATUS_LABELS[status as InternalCaseStatus];
  }
  return status;
}

type BadgeVariant = 'default' | 'blue' | 'amber' | 'green' | 'gray' | 'red';

export function internalStatusVariant(status: InternalCaseStatus | string): BadgeVariant {
  switch (status) {
    case 'NEW':
      return 'default';
    case 'VERIFYING':
      return 'blue';
    case 'WAITING_FOR_TRANSFER':
      return 'amber';
    case 'TRANSFERRED_TO_INVESTIGATION':
      return 'amber';
    case 'RESOLVED':
      return 'green';
    case 'SPAM':
      return 'red';
    default:
      return 'gray';
  }
}

export const INTERNAL_BADGE_CLASSES: Record<BadgeVariant, string> = {
  default: 'bg-[#F4F6F9] text-[#1E3A5F] border border-[#D8DEE6]',
  blue: 'bg-[#1E3A5F]/10 text-[#1E3A5F] border border-[#1E3A5F]/20',
  amber: 'bg-[#9A6700]/10 text-[#9A6700] border border-[#9A6700]/30',
  green: 'bg-[#1B6B3A]/10 text-[#1B6B3A] border border-[#1B6B3A]/30',
  gray: 'bg-gray-100 text-gray-500 border border-gray-200',
  red: 'bg-red-50 text-red-700 border border-red-200',
};

export function urgencyLabel(level: string | null | undefined): string {
  const key = level?.toUpperCase();
  if (key && key in URGENCY_LABELS) {
    return URGENCY_LABELS[key];
  }
  return level ?? '—';
}

export function formatInternalDate(iso: string | null | undefined): string {
  if (!iso) return '—';
  return new Date(iso).toLocaleString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export type AssignmentDisplay = {
  officerLabel: string | null;
  unitLabel: string | null;
  isMine: boolean;
  isUnassigned: boolean;
};

export function formatCaseAssignment(
  assignedOfficerId: string | null | undefined,
  assignedOfficerUsername: string | null | undefined,
  assignedUnitName: string | null | undefined,
  currentUserId: string | null | undefined,
): AssignmentDisplay {
  const isUnassigned = !assignedOfficerId;
  const isMine = Boolean(currentUserId && assignedOfficerId === currentUserId);
  const officerLabel = isUnassigned
    ? null
    : isMine
      ? ASSIGNMENT_LABEL_SELF
      : assignedOfficerUsername ?? ASSIGNMENT_LABEL_UNKNOWN_OFFICER;
  return {
    officerLabel,
    unitLabel: assignedUnitName ?? null,
    isMine,
    isUnassigned,
  };
}
