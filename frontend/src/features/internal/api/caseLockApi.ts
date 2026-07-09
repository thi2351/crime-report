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
  lockedByOfficerId: string | null; // null if the lock expired before the status lookup resolved it
  lockedByOfficerName?: string | null;
  expiresAt?: string | null;
};

export type CaseLockAcquireResult =
  | { kind: 'acquired'; lockToken: string; lockedByOfficerId: string }
  | { kind: 'conflict'; lockedByOfficerId: string | null; lockedByOfficerName?: string | null; expiresAt?: string | null };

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

/** Best-effort release on tab close via sendBeacon; hits the unauthenticated /release-beacon endpoint. */
export function releaseCaseLockBeacon(
  caseId: string,
  officerId: string,
  lockToken: string,
): void {
  const payload = JSON.stringify({ officerId, lockToken });
  const url = `/api/internal/report-cases/${caseId}/lock/release-beacon`;

  let sent = false;
  try {
    sent =
      typeof navigator.sendBeacon === 'function' &&
      navigator.sendBeacon(url, new Blob([payload], { type: 'application/json' }));
  } catch {
    // some browsers throw synchronously instead of returning false — fall through either way
  }
  if (sent) return;

  const token = getAccessToken();
  void fetch(url, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: payload,
    keepalive: true,
  }).catch(() => {
    // best-effort — nothing left to do if even the fallback fails
  });
}
