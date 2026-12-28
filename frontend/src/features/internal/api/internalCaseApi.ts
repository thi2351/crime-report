import { readEvidenceId } from '@/features/evidence/api/evidenceApi';
import { apiClient } from '@/shared/api/apiClient';
import type { PageResponse } from '@/features/report-case/api/reportCaseApi';
import type { CaseEventView } from '@/features/internal/caseEventViewUi';

export const URGENCY_ANSWER_LABELS: Record<string, string> = {
  HAS_WEAPON: 'Có vũ khí',
  IS_HAPPENING_NOW: 'Đang diễn ra',
  HAS_INJURED_PEOPLE: 'Có người bị thương',
};

export function urgencyAnswerIsTrue(
  answers: Record<string, boolean> | null | undefined,
  code: string,
): boolean {
  return Boolean(answers?.[code]);
}

export function trueUrgencyAnswers(
  answers: Record<string, boolean> | null | undefined,
): Array<{ code: string; label: string }> {
  if (!answers) return [];
  return Object.entries(answers)
    .filter(([, value]) => value)
    .map(([code]) => ({ code, label: URGENCY_ANSWER_LABELS[code] ?? code }));
}

export type InternalCaseStatus =
  | 'NEW'
  | 'VERIFYING'
  | 'WAITING_FOR_TRANSFER'
  | 'TRANSFERRED_TO_INVESTIGATION'
  | 'RESOLVED'
  | 'SPAM';

export type InternalCaseSummary = {
  id: string;
  caseCode: string;
  status: InternalCaseStatus;
  urgencyLevel: string | null;
  urgencyScore: number | null;
  urgencyStatus: string | null;
  categoryCode: string;
  categoryName: string;
  descriptionSummary: string;
  provinceCode: string | null;
  wardCode: string | null;
  reportedAt: string;
  urgencyAnswers: Record<string, boolean> | null;
  handlingUnitId: string | null;
  primaryOfficerId: string | null;
  primaryOfficerUsername: string | null;
  handlingUnitName: string | null;
};

export type InternalCaseLocation = {
  provinceCode: string | null;
  wardCode: string | null;
  addressText: string | null;
};

export type {
  CaseEventDetailItem,
  CaseEventView,
} from '@/features/internal/caseEventViewUi';

export type InternalEvidenceItem = {
  /** Database row id — use for React keys only. */
  id: string;
  /** Friendly id for `/api/internal/evidences/{id}/content` and upload confirm. */
  evidenceId: string;
  fileName: string;
  mimeType: string | null;
  uploadStatus: string;
  fileSize: number;
  uploadExpiresAt: string | null;
  visibleToCitizen: boolean;
  uploaderType: string;
};

export type CaseStaffMember = {
  userId: string;
  username: string;
  assignmentRole: 'PRIMARY' | 'SUPPORTING' | string;
  addedByUserId: string;
  addedByUsername: string | null;
  assignedAt: string;
};

export type InternalCaseDetail = {
  id: string;
  caseCode: string;
  status: InternalCaseStatus;
  categoryCode: string;
  categoryName: string;
  description: string;
  occurredAt: string | null;
  reportedAt: string;
  urgencyAnswers: Record<string, boolean> | null;
  urgencyScore: number | null;
  urgencyLevel: string | null;
  urgencyStatus: string | null;
  location: InternalCaseLocation;
  handlingUnitId: string | null;
  primaryOfficerId: string | null;
  receivingUnitId: string | null;
  primaryOfficerUsername: string | null;
  handlingUnitName: string | null;
  receivingUnitName: string | null;
  version: number;
  caseStaff: CaseStaffMember[];
  evidenceSummary: {
    totalFiles: number;
    pendingUpload: number;
    uploaded: number;
    expired: number;
  };
  activityLog: CaseEventView[];
  evidence: InternalEvidenceItem[];
};

type InternalEvidenceItemWire = Omit<InternalEvidenceItem, 'evidenceId'> & {
  friendlyEvidenceId?: string;
};

type InternalCaseDetailWire = Omit<InternalCaseDetail, 'evidence'> & {
  evidence?: InternalEvidenceItemWire[];
};

function mapInternalEvidenceItem(w: InternalEvidenceItemWire): InternalEvidenceItem {
  const { friendlyEvidenceId, ...rest } = w;
  return {
    ...rest,
    evidenceId: readEvidenceId({ friendlyEvidenceId }),
  };
}

function mapInternalCaseDetail(raw: InternalCaseDetailWire): InternalCaseDetail {
  return {
    ...raw,
    evidence: (raw.evidence ?? []).map(mapInternalEvidenceItem),
  };
}

const BASE = '/api/internal/report-cases';

export type DutyShiftMe = {
  onDuty: boolean;
  unitId: string | null;
  unitName: string | null;
  wardCode: string | null;
  shiftEndsAt: string | null;
};

export function getMyDutyShift(): Promise<DutyShiftMe> {
  return apiClient<DutyShiftMe>('/api/internal/duty-shifts/me');
}

export type ListInternalCasesParams = {
  page?: number;
  size?: number;
  status?: InternalCaseStatus | null;
  urgencyLevel?: string | null;
  categoryCode?: string | null;
  provinceCode?: string | null;
  wardCode?: string | null;
  reportedFrom?: string | null;
  reportedTo?: string | null;
  assignedToMe?: boolean;
  unitQueue?: boolean;
  queuePhase?: 'VERIFICATION' | 'INVESTIGATION';
  search?: string | null;
  sortKey?: 'caseCode' | 'urgency' | 'status' | 'category' | 'reportedAt' | 'primaryOfficer';
  sortDirection?: 'asc' | 'desc';
};

export function listInternalCases(
  params: ListInternalCasesParams = {},
): Promise<PageResponse<InternalCaseSummary>> {
  const search = new URLSearchParams({
    page: String(params.page ?? 0),
    size: String(params.size ?? 20),
    sortDirection: params.sortDirection ?? 'desc',
  });
  if (params.sortKey) search.set('sortKey', params.sortKey);
  if (params.status) search.set('status', params.status);
  if (params.urgencyLevel) search.set('urgencyLevel', params.urgencyLevel);
  if (params.categoryCode) search.set('categoryCode', params.categoryCode);
  if (params.provinceCode) search.set('provinceCode', params.provinceCode);
  if (params.wardCode) search.set('wardCode', params.wardCode);
  if (params.reportedFrom) search.set('reportedFrom', params.reportedFrom);
  if (params.reportedTo) search.set('reportedTo', params.reportedTo);
  if (params.assignedToMe) search.set('assignedToMe', 'true');
  if (params.unitQueue) search.set('unitQueue', 'true');
  if (params.queuePhase) search.set('queuePhase', params.queuePhase);
  if (params.search?.trim()) search.set('search', params.search.trim());
  return apiClient<PageResponse<InternalCaseSummary>>(`${BASE}?${search}`);
}

export function getInternalCaseDetail(caseId: string): Promise<InternalCaseDetail> {
  return apiClient<InternalCaseDetailWire>(`${BASE}/${encodeURIComponent(caseId)}`).then(
    mapInternalCaseDetail,
  );
}

export function claimInternalCase(caseId: string): Promise<InternalCaseDetail> {
  return apiClient<InternalCaseDetailWire>(`${BASE}/${encodeURIComponent(caseId)}/claim`, {
    method: 'POST',
    body: {},
  }).then(mapInternalCaseDetail);
}

export function assignPrimaryOfficer(
  caseId: string,
  body: { assignedOfficerId: string; version: number },
): Promise<void> {
  return apiClient<void>(`${BASE}/${encodeURIComponent(caseId)}/assignment`, {
    method: 'PATCH',
    body,
  });
}

export function addCaseStaff(caseId: string, userId: string): Promise<InternalCaseDetail> {
  return apiClient<InternalCaseDetailWire>(`${BASE}/${encodeURIComponent(caseId)}/staff`, {
    method: 'POST',
    body: { userId },
  }).then(mapInternalCaseDetail);
}

export function removeCaseStaff(caseId: string, userId: string): Promise<void> {
  return apiClient<void>(`${BASE}/${encodeURIComponent(caseId)}/staff/${encodeURIComponent(userId)}`, {
    method: 'DELETE',
  });
}

export type PoliceUnitSummary = {
  id: string;
  code: string;
  name: string;
  unitType: string;
  provinceCode: string | null;
  wardCode: string | null;
};

export type InvestigationTargetScope = 'WARD_GENERAL' | 'PROVINCE_SPECIALIZED';

export type InvestigationTargetUnit = PoliceUnitSummary & {
  scope: InvestigationTargetScope;
};

export function listInvestigationTargetUnits(caseId: string): Promise<InvestigationTargetUnit[]> {
  return apiClient<InvestigationTargetUnit[]>(
    `${BASE}/${encodeURIComponent(caseId)}/investigation-target-units`,
  );
}

export function initiateInvestigationHandoff(
  caseId: string,
  body: {
    targetUnitId: string;
    reason: string;
    version: number;
  },
): Promise<{ routingRequestId: string }> {
  return apiClient<{ routingRequestId: string }>(
    `${BASE}/${encodeURIComponent(caseId)}/investigation-handoff-requests`,
    { method: 'POST', body },
  );
}

export type RoutingType = 'TRANSFER' | 'ESCALATE' | 'INVESTIGATION';

export type RoutingTargetOption = {
  unit: PoliceUnitSummary;
  routingType: RoutingType;
};

export type PendingRoutingRequest = {
  routingRequestId: string;
  caseId: string;
  caseCode: string;
  routingType: RoutingType;
  fromUnitId: string;
  toUnitId: string;
  fromUnitName: string;
  toUnitName: string;
  reason: string;
  initiatedAt: string;
};

export type RoutingTargetUnits = {
  targets: RoutingTargetOption[];
  recommendedInvestigationUnits?: PoliceUnitSummary[];
};

export function getRoutingTargetUnits(caseId: string): Promise<RoutingTargetUnits> {
  return apiClient<RoutingTargetUnits>(
    `${BASE}/${encodeURIComponent(caseId)}/routing-target-units`,
  );
}

export function initiateCaseRouting(
  caseId: string,
  body: {
    targetUnitId: string;
    reason: string;
    version: number;
  },
): Promise<{ routingRequestId: string }> {
  return apiClient<{ routingRequestId: string }>(
    `${BASE}/${encodeURIComponent(caseId)}/routing-requests`,
    { method: 'POST', body },
  );
}

export function listPendingRoutingRequests(): Promise<PendingRoutingRequest[]> {
  return apiClient<PendingRoutingRequest[]>('/api/internal/routing-requests?status=PENDING');
}

export function acceptRoutingRequest(routingRequestId: string): Promise<void> {
  return apiClient<void>(`/api/internal/routing-requests/${encodeURIComponent(routingRequestId)}/accept`, {
    method: 'POST',
    body: {},
  });
}

export function rejectRoutingRequest(routingRequestId: string, reason?: string): Promise<void> {
  return apiClient<void>(`/api/internal/routing-requests/${encodeURIComponent(routingRequestId)}/reject`, {
    method: 'POST',
    body: reason ? { reason } : {},
  });
}

export const SPAM_CLOSURE_DESCRIPTION = 'Báo cáo của bạn được đánh dấu là tin giả.';

export const MAX_CLOSURE_ATTACHMENT_BYTES = 104_857_600;

export type CloseCaseRequest = {
  toStatus: 'RESOLVED' | 'SPAM';
  version: number;
  description?: string;
  attachmentId?: string;
  lockToken?: string | null;
};

export type InitiateClosureAttachmentResponse = {
  attachmentId: string;
  uploadUrl: string;
};

export function initiateClosureAttachment(
  caseId: string,
  body: { fileName: string; mimeType: string; fileSize: number },
): Promise<InitiateClosureAttachmentResponse> {
  return apiClient<InitiateClosureAttachmentResponse>(
    `${BASE}/${encodeURIComponent(caseId)}/closure-attachments/initiate`,
    { method: 'POST', body },
  );
}

export async function confirmClosureAttachmentUpload(attachmentId: string): Promise<void> {
  await apiClient<void>(
    `/api/internal/closure-attachments/${encodeURIComponent(attachmentId)}/confirm-upload`,
    { method: 'POST', body: {} },
  );
}

export function closeCase(caseId: string, body: CloseCaseRequest): Promise<void> {
  return apiClient<void>(`${BASE}/${encodeURIComponent(caseId)}/close`, {
    method: 'POST',
    body,
  });
}

export type ReporterContact = {
  fullName: string | null;
  phoneNumber: string | null;
  email: string | null;
  address: string | null;
};

export function decryptReporterIdentity(caseId: string, reason: string): Promise<ReporterContact> {
  return apiClient<ReporterContact>(
    `${BASE}/${encodeURIComponent(caseId)}/reporter-identity/decrypt`,
    { method: 'POST', body: { reason } },
  );
}

export function reopenCase(
  caseId: string,
  body: { version: number; lockToken?: string | null },
): Promise<void> {
  return apiClient<void>(`${BASE}/${encodeURIComponent(caseId)}/reopen`, {
    method: 'POST',
    body,
  });
}
