import { apiClient } from '@/shared/api/apiClient';

// ── Shared enums / types ──────────────────────────────────────────────────────

export type PublicCaseStatus =
  | 'RECEIVED'
  | 'UNDER_REVIEW'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'REJECTED';

export type EvidenceSummary = {
  totalFiles: number;
  pendingUpload: number;
  uploaded: number;
  expired: number;
};

export type PageResponse<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

// ── Submit ────────────────────────────────────────────────────────────────────

export type SubmitCaseRequest = {
  categoryCode: string;
  description: string;
  occurredAt: string;
  latitude: number;
  longitude: number;
  /** DVHC province id as string (e.g. "12" = Hồ Chí Minh) — used for dispatch jurisdiction. */
  provinceCode: string;
  /** DVHC ward id as string (e.g. "7948" = Bến Thành) — used for dispatch jurisdiction. */
  wardCode: string;
  addressText?: string;
  urgencyAnswers: {
    hasWeapon: boolean;
    isHappeningNow: boolean;
    hasInjuredPeople: boolean;
  };
  evidenceFiles?: Array<{
    fileName: string;
    mimeType: string;
    fileSize: number;
  }>;
};

export type EvidenceUploadUrl = {
  evidenceId: string;
  uploadUrl: string;
};

export type SubmitCaseResult = {
  caseCode: string;
  publicStatus: PublicCaseStatus;
  message: string;
  evidenceUploadUrls: EvidenceUploadUrl[];
};

// ── List ──────────────────────────────────────────────────────────────────────

export type CitizenCaseSummary = {
  caseCode: string;
  publicStatus: PublicCaseStatus;
  message: string;
  reportedAt: string;
  categoryCode: string;
  categoryName: string;
  descriptionSummary: string;
  evidenceSummary: EvidenceSummary;
};

// ── Detail ────────────────────────────────────────────────────────────────────

export type CaseLocation = {
  provinceCode: string | null;
  wardCode: string | null;
  addressText: string | null;
};

export type TimelineEntry = {
  publicStatus: PublicCaseStatus;
  message: string;
  changedAt: string;
};

export type EvidenceItem = {
  evidenceId: string;
  fileName: string;
  mimeType: string | null;
  uploadStatus: string;
  uploadExpiresAt: string | null;
};

export type CaseDetail = {
  caseCode: string;
  publicStatus: PublicCaseStatus;
  message: string;
  description: string;
  occurredAt: string | null;
  reportedAt: string;
  location: CaseLocation;
  timeline: TimelineEntry[];
  evidenceSummary: EvidenceSummary;
  evidence: EvidenceItem[];
};

// ── API functions ─────────────────────────────────────────────────────────────

const BASE = '/api/citizen/report-cases';

export function submitCase(body: SubmitCaseRequest): Promise<SubmitCaseResult> {
  return apiClient<SubmitCaseResult>(BASE, { method: 'POST', body });
}

export function getCaseDetail(caseCode: string): Promise<CaseDetail> {
  return apiClient<CaseDetail>(`${BASE}/${encodeURIComponent(caseCode)}`);
}

export function listMyCases(
  statusFilter?: PublicCaseStatus | null,
  page = 0,
  size = 20,
): Promise<PageResponse<CitizenCaseSummary>> {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
    sortDirection: 'desc',
  });
  if (statusFilter) params.set('status', statusFilter);
  return apiClient<PageResponse<CitizenCaseSummary>>(`${BASE}?${params}`);
}

export type PublicCategory = {
  code: string;
  name: string;
};

export function listPublicCategories(): Promise<PublicCategory[]> {
  return apiClient<PublicCategory[]>('/api/public/categories', { auth: false });
}
