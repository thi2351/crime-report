import { authorizedFetch, parseProblem } from '@/shared/api/apiClient';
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

export async function acquireCaseLock(caseId: string): Promise<CaseLockAcquireResult> {
  const response = await authorizedFetch(`/api/internal/report-cases/${caseId}/lock`, {
    method: 'POST',
  });

  let parsed: unknown;
  const text = await response.text();
  if (text.trim() !== '') {
    try {
      parsed = JSON.parse(text) as unknown;
    } catch {
      parsed = undefined;
    }
  }

  if (response.status === 423) {
    const data = (parsed ?? {}) as Partial<CaseLockConflict>;
    return {
      kind: 'conflict',
      lockedByOfficerId: data.lockedByOfficerId ?? null,
      lockedByOfficerName: data.lockedByOfficerName ?? null,
      expiresAt: data.expiresAt ?? null,
    };
  }

  if (!response.ok) {
    const problem: ProblemDetail =
      parsed && typeof parsed === 'object'
        ? (parsed as ProblemDetail)
        : { status: response.status, detail: response.statusText };
    throw new ApiError(response.status, problem);
  }

  const success = parsed as CaseLockAcquireSuccess;
  return {
    kind: 'acquired',
    lockToken: success.lockToken,
    lockedByOfficerId: success.lockedByOfficerId,
  };
}

export async function heartbeatCaseLock(caseId: string, lockToken: string): Promise<void> {
  const response = await authorizedFetch(`/api/internal/report-cases/${caseId}/lock/heartbeat`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ lockToken }),
  });
  if (!response.ok) {
    throw new ApiError(response.status, await parseProblem(response));
  }
}

export async function releaseCaseLock(caseId: string, lockToken: string): Promise<void> {
  const response = await authorizedFetch(`/api/internal/report-cases/${caseId}/lock`, {
    method: 'DELETE',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ lockToken }),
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
