import type { PublicCaseStatus } from '@/features/report-case/api/reportCaseApi';
import type { TintedBadge } from '@/shared/components/TintedStatusBadge';

/** The only wording citizens see for a case status. */
export const CITIZEN_STATUS_LABELS: Record<PublicCaseStatus, string> = {
  RECEIVED: 'Đã tiếp nhận',
  UNDER_REVIEW: 'Đang xem xét',
  IN_PROGRESS: 'Đang điều tra',
  COMPLETED: 'Đã đóng',
  REJECTED: 'Từ chối',
};

const CITIZEN_STATUS_COLORS: Record<PublicCaseStatus, Omit<TintedBadge, 'label'>> = {
  RECEIVED: { color: '#374151', bg: '#F3F4F6' },
  UNDER_REVIEW: { color: '#1D4ED8', bg: '#EEF4FF' },
  IN_PROGRESS: { color: '#EA580C', bg: '#FFF3E8' },
  COMPLETED: { color: '#15803D', bg: '#EDFFF5' },
  REJECTED: { color: '#6B7280', bg: '#F3F4F6' },
};

export function citizenStatusBadge(status: PublicCaseStatus): TintedBadge {
  return { ...CITIZEN_STATUS_COLORS[status], label: CITIZEN_STATUS_LABELS[status] };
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
