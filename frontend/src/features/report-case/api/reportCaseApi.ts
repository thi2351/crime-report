import { apiClient } from '@/shared/api/apiClient';
import { authorizedFetch } from '@/shared/api/apiClient';
import { readEvidenceId } from '@/features/evidence/api/evidenceApi';

// ── Shared enums / types ──────────────────────────────────────────────────────

export type PublicCaseStatus =
  | 'RECEIVED'
  | 'UNDER_REVIEW'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'REJECTED';

export function isCaseClosedForCitizen(status: PublicCaseStatus): boolean {
  return status === 'COMPLETED' || status === 'REJECTED';
}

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
  urgencyAnswers: Record<string, boolean>;
  anonymityAcknowledged: boolean;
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

type EvidenceUploadUrlWire = {
  friendlyEvidenceId: string;
  uploadUrl: string;
};

type SubmitCaseResultWire = Omit<SubmitCaseResult, 'evidenceUploadUrls'> & {
  evidenceUploadUrls?: EvidenceUploadUrlWire[];
};

type EvidenceItemWire = Omit<EvidenceItem, 'evidenceId'> & {
  friendlyEvidenceId: string;
};

type CaseDetailWire = Omit<CaseDetail, 'evidence'> & {
  evidence?: EvidenceItemWire[];
};

function mapEvidenceUploadUrl(w: EvidenceUploadUrlWire): EvidenceUploadUrl {
  return { evidenceId: w.friendlyEvidenceId, uploadUrl: w.uploadUrl };
}

function mapEvidenceItem(w: EvidenceItemWire): EvidenceItem {
  return {
    evidenceId: readEvidenceId(w),
    fileName: w.fileName,
    mimeType: w.mimeType,
    uploadStatus: w.uploadStatus,
    uploadExpiresAt: w.uploadExpiresAt,
  };
}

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
  closureResult?: ClosureResult | null;
};

export type ClosureResult = {
  description: string;
  fileName?: string | null;
  hasFile: boolean;
};

// ── API functions ─────────────────────────────────────────────────────────────

const BASE = '/api/citizen/report-cases';

export function submitCase(body: SubmitCaseRequest): Promise<SubmitCaseResult> {
  return apiClient<SubmitCaseResultWire>(BASE, { method: 'POST', body }).then((raw) => ({
    caseCode: raw.caseCode,
    publicStatus: raw.publicStatus,
    message: raw.message,
    evidenceUploadUrls: (raw.evidenceUploadUrls ?? []).map(mapEvidenceUploadUrl),
  }));
}

export function getCaseDetail(caseCode: string): Promise<CaseDetail> {
  return apiClient<CaseDetailWire>(`${BASE}/${encodeURIComponent(caseCode)}`).then((raw) => ({
    ...raw,
    evidence: (raw.evidence ?? []).map(mapEvidenceItem),
  }));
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

export type CitizenUrgencyCriterion = {
  code: string;
  questionText: string;
  sortOrder: number;
};

export function getUrgencyCriteria(categoryCode: string): Promise<CitizenUrgencyCriterion[]> {
  return apiClient<CitizenUrgencyCriterion[]>(
    `${BASE}/urgency-criteria?categoryCode=${encodeURIComponent(categoryCode)}`,
  );
}

export function closureFilePath(caseCode: string): string {
  return `${BASE}/${encodeURIComponent(caseCode)}/closure-file`;
}

export async function fetchClosureFileBlob(caseCode: string, signal?: AbortSignal): Promise<Blob> {
  const response = await authorizedFetch(closureFilePath(caseCode), { signal });
  if (!response.ok) {
    throw new Error(`GET failed (${response.status})`);
  }
  return response.blob();
}
