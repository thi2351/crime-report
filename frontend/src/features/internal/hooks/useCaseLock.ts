import { useEffect, useState } from 'react';
import {
  acquireCaseLock,
  heartbeatCaseLock,
  releaseCaseLock,
  releaseCaseLockBeacon,
} from '@/features/internal/api/caseLockApi';
import { getStoredUser } from '@/features/auth/authStorage';

const HEARTBEAT_MS = 60_000;

export type CaseLockMode = 'idle' | 'owner' | 'readOnly';

export type CaseLockState = {
  mode: CaseLockMode;
  lockToken: string | null;
  lockedByOfficerId: string | null;
  lockedByOfficerName: string | null;
  loading: boolean;
};

const INITIAL: CaseLockState = {
  mode: 'idle',
  lockToken: null,
  lockedByOfficerId: null,
  lockedByOfficerName: null,
  loading: true,
};

export function useCaseLock(caseId: string | undefined, officerId: string | null, active: boolean) {
  const [state, setState] = useState<CaseLockState>(INITIAL);

  const canAcquire =
    Boolean(caseId && officerId) &&
    (getStoredUser()?.permissions?.includes('case_lock:acquire') ?? false);

  useEffect(() => {
    if (!active || !canAcquire || !caseId || !officerId) {
      setState({ ...INITIAL, loading: false });
      return;
    }
    // Rebind as const: TS narrows the closed-over param at the guard above, but that narrowing
    // doesn't reliably carry into nested function declarations below (run, onBeforeUnload).
    const activeCaseId = caseId;
    const activeOfficerId = officerId;

    let cancelled = false;
    let heartbeatTimer: ReturnType<typeof setInterval> | null = null;
    // Scoped to this effect instance so a stale token from a previous case can't leak into its release calls.
    let acquiredToken: string | null = null;

    async function attemptAcquire(caseId: string, officerId: string, isRetry: boolean) {
      const result = await acquireCaseLock(caseId, officerId);

      if (cancelled) {
        // Torn down mid-request (StrictMode remount or fast case switch) — release instead of leaving it orphaned.
        if (result.kind === 'acquired') {
          void releaseCaseLock(caseId, officerId, result.lockToken).catch(() => {});
        }
        return;
      }

      if (result.kind === 'acquired') {
        acquiredToken = result.lockToken;
        setState({
          mode: 'owner',
          lockToken: result.lockToken,
          lockedByOfficerId: result.lockedByOfficerId,
          lockedByOfficerName: null,
          loading: false,
        });
        heartbeatTimer = setInterval(() => {
          const token = acquiredToken;
          if (!token) return;
          void heartbeatCaseLock(caseId, officerId, token).catch(() => {
            acquiredToken = null;
            setState((s) => ({
              ...s,
              mode: 'idle',
              lockToken: null,
            }));
          });
        }, HEARTBEAT_MS);
        return;
      }

      if (!isRetry && result.lockedByOfficerId === officerId) {
        // Almost always our own duplicate acquire racing above — retry once it releases.
        await new Promise((resolve) => setTimeout(resolve, 250));
        if (cancelled) return;
        await attemptAcquire(caseId, officerId, true);
        return;
      }

      setState({
        mode: 'readOnly',
        lockToken: null,
        lockedByOfficerId: result.lockedByOfficerId,
        lockedByOfficerName: result.lockedByOfficerName ?? null,
        loading: false,
      });
    }

    async function run() {
      setState((s) => ({ ...s, loading: true }));
      try {
        await attemptAcquire(activeCaseId, activeOfficerId, false);
      } catch {
        if (!cancelled) {
          setState({ ...INITIAL, loading: false });
        }
      }
    }

    void run();

    function onBeforeUnload() {
      const token = acquiredToken;
      if (token) {
        releaseCaseLockBeacon(activeCaseId, activeOfficerId, token);
      }
    }

    window.addEventListener('beforeunload', onBeforeUnload);

    return () => {
      cancelled = true;
      window.removeEventListener('beforeunload', onBeforeUnload);
      if (heartbeatTimer) clearInterval(heartbeatTimer);
      const token = acquiredToken;
      if (token) {
        void releaseCaseLock(activeCaseId, activeOfficerId, token).catch(() => {
          // best-effort on unmount/case change
        });
      }
    };
  }, [active, canAcquire, caseId, officerId]);

  return {
    ...state,
    readOnlyLock: state.mode === 'readOnly',
    ownsLock: state.mode === 'owner',
    lockToken: state.lockToken,
  };
}
