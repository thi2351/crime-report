import { authorizedFetch } from '@/shared/api/apiClient';
import { getAccessToken } from '@/features/auth/authStorage';
import { ApiError, type ProblemDetail } from '@/shared/api/types';

export type CaseLockAcquireSuccess = {
  acquired: true;
  lockToken: string;
  lockedByOfficerId: string;
};

export type CaseLockConflict = {
  acquired: false;
  lockedByOfficerId: string;
  lockedByOfficerName?: string | null;
  expiresAt?: string | null;
};

export type CaseLockAcquireResult =
  | { kind: 'acquired'; lockToken: string; lockedByOfficerId: string }
  | { kind: 'conflict'; lockedByOfficerId: string; lockedByOfficerName?: string | null; expiresAt?: string | null };

export type CaseLockStatus = {
  lockedByOfficerId: string | null;
  lockedAt: string | null;
  expiresAt: string | null;
  lockToken: string | null;
};

async function parseProblem(response: Response): Promise<ProblemDetail> {
  try {
    const data = (await response.json()) as ProblemDetail;
    return data ?? { status: response.status };
  } catch {
    return { status: response.status, detail: response.statusText };
  }
}

export async function acquireCaseLock(
  caseId: string,
  officerId: string,
): Promise<CaseLockAcquireResult> {
  const response = await authorizedFetch(`/api/internal/report-cases/${caseId}/lock`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ officerId }),
  });

  const data = (await response.json()) as CaseLockAcquireSuccess | CaseLockConflict;

  if (response.status === 423) {
    return {
      kind: 'conflict',
      lockedByOfficerId: data.lockedByOfficerId,
      lockedByOfficerName: 'lockedByOfficerName' in data ? data.lockedByOfficerName : null,
      expiresAt: 'expiresAt' in data ? data.expiresAt : null,
    };
  }

  if (!response.ok) {
    throw new ApiError(response.status, await parseProblem(response));
  }

  const success = data as CaseLockAcquireSuccess;
  return {
    kind: 'acquired',
    lockToken: success.lockToken,
    lockedByOfficerId: success.lockedByOfficerId,
  };
}

export async function getCaseLockStatus(caseId: string): Promise<CaseLockStatus> {
  const response = await authorizedFetch(`/api/internal/report-cases/${caseId}/lock`);
  if (!response.ok) {
    throw new ApiError(response.status, await parseProblem(response));
  }
  return (await response.json()) as CaseLockStatus;
}

export async function heartbeatCaseLock(
  caseId: string,
  officerId: string,
  lockToken: string,
): Promise<void> {
  const response = await authorizedFetch(`/api/internal/report-cases/${caseId}/lock/heartbeat`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ officerId, lockToken }),
  });
  if (!response.ok) {
    throw new ApiError(response.status, await parseProblem(response));
  }
}

export async function releaseCaseLock(
  caseId: string,
  officerId: string,
  lockToken: string,
): Promise<void> {
  const response = await authorizedFetch(`/api/internal/report-cases/${caseId}/lock`, {
    method: 'DELETE',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ officerId, lockToken }),
  });
  if (!response.ok) {
    throw new ApiError(response.status, await parseProblem(response));
  }
}

/** Best-effort release when the tab is closing (includes auth header). */
export function releaseCaseLockBeacon(
  caseId: string,
  officerId: string,
  lockToken: string,
): void {
  const token = getAccessToken();
  if (!token) return;
  const payload = JSON.stringify({ officerId, lockToken });
  void fetch(`/api/internal/report-cases/${caseId}/lock`, {
    method: 'DELETE',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`,
    },
    body: payload,
    keepalive: true,
  });
}
