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
  default: 'bg-[#F3F4F6] text-[#374151]',
  blue: 'bg-[#EEF4FF] text-[#1D4ED8]',
  amber: 'bg-[#FFF7ED] text-[#EA580C]',
  green: 'bg-[#EDFFF5] text-[#15803D]',
  gray: 'bg-gray-100 text-gray-500',
  red: 'bg-red-50 text-red-700',
};

export type TintedBadge = { color: string; bg: string; label: string };

export function internalStatusTinted(status: InternalCaseStatus | string): TintedBadge {
  const label = internalStatusLabel(status);
  switch (status) {
    case 'NEW':
      return { color: '#374151', bg: '#F3F4F6', label };
    case 'VERIFYING':
      return { color: '#1D4ED8', bg: '#EEF4FF', label };
    case 'WAITING_FOR_TRANSFER':
      return { color: '#EA580C', bg: '#FFF3E8', label };
    case 'TRANSFERRED_TO_INVESTIGATION':
      return { color: '#6D28D9', bg: '#F5F0FF', label };
    case 'RESOLVED':
      return { color: '#15803D', bg: '#EDFFF5', label };
    case 'SPAM':
      return { color: '#DC2626', bg: '#FEF2F2', label };
    default:
      return { color: '#6B7280', bg: '#F3F4F6', label };
  }
}

export function urgencyTinted(level: string | null | undefined): TintedBadge {
  const label = urgencyLabel(level);
  const key = level?.toUpperCase();
  switch (key) {
    case 'CRITICAL':
      return { color: '#DC2626', bg: '#FFF2F2', label };
    case 'HIGH':
      return { color: '#EA580C', bg: '#FFF7ED', label };
    case 'MEDIUM':
      return { color: '#2563EB', bg: '#EFF6FF', label };
    case 'LOW':
      return { color: '#6B7280', bg: '#F3F4F6', label };
    default:
      return { color: '#6B7280', bg: '#F3F4F6', label };
  }
}

export function urgencyDotColor(level: string | null | undefined): string {
  const key = level?.toUpperCase();
  switch (key) {
    case 'CRITICAL':
      return '#DC2626';
    case 'HIGH':
      return '#EA580C';
    case 'MEDIUM':
      return '#2563EB';
    case 'LOW':
      return '#6B7280';
    default:
      return '#9E988F';
  }
}

export function TintedStatusBadge({ badge }: { badge: TintedBadge }) {
  return (
    <span
      className="inline-flex h-[17px] items-center rounded px-1.5 text-[10.5px] font-semibold whitespace-nowrap"
      style={{ color: badge.color, backgroundColor: badge.bg }}
    >
      {badge.label}
    </span>
  );
}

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
