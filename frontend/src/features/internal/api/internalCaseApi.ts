import { apiClient } from '@/shared/api/apiClient';
import type { PageResponse } from '@/features/report-case/api/reportCaseApi';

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
  hasWeapon: boolean;
  isHappeningNow: boolean;
  hasInjuredPeople: boolean;
  assignedUnitId: string | null;
  assignedOfficerId: string | null;
  assignedOfficerUsername: string | null;
  assignedUnitName: string | null;
};

export type InternalCaseLocation = {
  provinceCode: string | null;
  wardCode: string | null;
  addressText: string | null;
};

export type InternalStatusHistoryEntry = {
  fromStatus: string | null;
  toStatus: string;
  reason: string | null;
  changedAt: string;
};

export type InternalEvidenceItem = {
  id: string;
  fileName: string;
  mimeType: string | null;
  uploadStatus: string;
  fileSize: number;
  uploadExpiresAt: string | null;
  visibleToCitizen: boolean;
  uploaderType: string;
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
  hasWeapon: boolean;
  isHappeningNow: boolean;
  hasInjuredPeople: boolean;
  urgencyScore: number | null;
  urgencyLevel: string | null;
  urgencyStatus: string | null;
  location: InternalCaseLocation;
  assignedUnitId: string | null;
  assignedOfficerId: string | null;
  assignedOfficerUsername: string | null;
  assignedUnitName: string | null;
  version: number;
  evidenceSummary: {
    totalFiles: number;
    pendingUpload: number;
    uploaded: number;
    expired: number;
  };
  statusHistory: InternalStatusHistoryEntry[];
  evidence: InternalEvidenceItem[];
};

const BASE = '/api/internal/report-cases';

export type ListInternalCasesParams = {
  page?: number;
  size?: number;
  status?: InternalCaseStatus | null;
  urgencyLevel?: string | null;
  categoryCode?: string | null;
  provinceCode?: string | null;
  wardCode?: string | null;
  assignedToMe?: boolean;
  search?: string | null;
};

export function listInternalCases(
  params: ListInternalCasesParams = {},
): Promise<PageResponse<InternalCaseSummary>> {
  const search = new URLSearchParams({
    page: String(params.page ?? 0),
    size: String(params.size ?? 20),
    sortDirection: 'desc',
  });
  if (params.status) search.set('status', params.status);
  if (params.urgencyLevel) search.set('urgencyLevel', params.urgencyLevel);
  if (params.categoryCode) search.set('categoryCode', params.categoryCode);
  if (params.provinceCode) search.set('provinceCode', params.provinceCode);
  if (params.wardCode) search.set('wardCode', params.wardCode);
  if (params.assignedToMe) search.set('assignedToMe', 'true');
  if (params.search?.trim()) search.set('search', params.search.trim());
  return apiClient<PageResponse<InternalCaseSummary>>(`${BASE}?${search}`);
}

export function getInternalCaseDetail(caseId: string): Promise<InternalCaseDetail> {
  return apiClient<InternalCaseDetail>(`${BASE}/${encodeURIComponent(caseId)}`);
}

export type PoliceUnitSummary = {
  id: string;
  code: string;
  name: string;
  unitType: string;
  provinceCode: string | null;
  wardCode: string | null;
};

export type ChangeInternalCaseStatusParams = {
  toStatus: InternalCaseStatus;
  assignedUnitId?: string | null;
  reason?: string | null;
  version: number;
  lockToken?: string | null;
};

export function listInvestigationUnits(params: {
  provinceCode?: string | null;
  wardCode?: string | null;
} = {}): Promise<PoliceUnitSummary[]> {
  const search = new URLSearchParams();
  if (params.provinceCode) search.set('provinceCode', params.provinceCode);
  if (params.wardCode) search.set('wardCode', params.wardCode);
  const query = search.toString();
  return apiClient<PoliceUnitSummary[]>(
    `/api/internal/police-units${query ? `?${query}` : ''}`,
  );
}

export function changeInternalCaseStatus(
  caseId: string,
  body: ChangeInternalCaseStatusParams,
): Promise<void> {
  return apiClient<void>(`${BASE}/${encodeURIComponent(caseId)}/status`, {
    method: 'PATCH',
    body,
  });
}

export type RoutingType = 'TRANSFER' | 'ESCALATE';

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
