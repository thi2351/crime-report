import type { PublicCaseStatus } from '@/features/report-case/api/reportCaseApi';

export type TintedBadge = {
  color: string;
  bg: string;
  label: string;
};

const CITIZEN_STATUS: Record<PublicCaseStatus, TintedBadge> = {
  RECEIVED: { color: '#374151', bg: '#F3F4F6', label: 'Đã tiếp nhận' },
  UNDER_REVIEW: { color: '#1D4ED8', bg: '#EEF4FF', label: 'Đang xem xét' },
  IN_PROGRESS: { color: '#EA580C', bg: '#FFF3E8', label: 'Đang điều tra' },
  COMPLETED: { color: '#15803D', bg: '#EDFFF5', label: 'Đã đóng' },
  REJECTED: { color: '#6B7280', bg: '#F3F4F6', label: 'Từ chối' },
};

export function citizenStatusBadge(status: PublicCaseStatus): TintedBadge {
  return CITIZEN_STATUS[status];
}

export function citizenStatusDotColor(status: PublicCaseStatus): string {
  switch (status) {
    case 'IN_PROGRESS':
      return '#C05E1A';
    case 'UNDER_REVIEW':
      return '#1E5BAD';
    case 'COMPLETED':
      return '#276A3F';
    case 'REJECTED':
      return '#6B7280';
    default:
      return '#5B5651';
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
