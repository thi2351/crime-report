import { useCallback, useEffect, useRef, useState } from 'react';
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

export function useCaseLock(caseId: string | undefined, officerId: string | null) {
  const [state, setState] = useState<CaseLockState>(INITIAL);
  const lockTokenRef = useRef<string | null>(null);
  const caseIdRef = useRef(caseId);
  const officerIdRef = useRef(officerId);

  caseIdRef.current = caseId;
  officerIdRef.current = officerId;
  lockTokenRef.current = state.lockToken;

  const canAcquire =
    Boolean(caseId && officerId) &&
    (getStoredUser()?.permissions?.includes('case_lock:acquire') ?? false);

  const releaseCurrent = useCallback(async () => {
    const cid = caseIdRef.current;
    const oid = officerIdRef.current;
    const token = lockTokenRef.current;
    if (!cid || !oid || !token) return;
    try {
      await releaseCaseLock(cid, oid, token);
    } catch {
      // best-effort on unmount
    }
    lockTokenRef.current = null;
  }, []);

  useEffect(() => {
    if (!canAcquire || !caseId || !officerId) {
      setState({ ...INITIAL, loading: false });
      return;
    }

    let cancelled = false;
    let heartbeatTimer: ReturnType<typeof setInterval> | null = null;

    async function run() {
      if (!caseId || !officerId) return;
      setState((s) => ({ ...s, loading: true }));
      try {
        const result = await acquireCaseLock(caseId, officerId);
        if (cancelled) return;

        if (result.kind === 'acquired') {
          lockTokenRef.current = result.lockToken;
          setState({
            mode: 'owner',
            lockToken: result.lockToken,
            lockedByOfficerId: result.lockedByOfficerId,
            lockedByOfficerName: null,
            loading: false,
          });
          heartbeatTimer = setInterval(() => {
            const token = lockTokenRef.current;
            if (!token || !caseIdRef.current || !officerIdRef.current) return;
            void heartbeatCaseLock(caseIdRef.current, officerIdRef.current, token).catch(() => {
              lockTokenRef.current = null;
              setState((s) => ({
                ...s,
                mode: 'idle',
                lockToken: null,
              }));
            });
          }, HEARTBEAT_MS);
          return;
        }

        let officerName = result.lockedByOfficerName ?? null;
        if (!officerName && result.lockedByOfficerId) {
          officerName = result.lockedByOfficerId;
        }

        setState({
          mode: 'readOnly',
          lockToken: null,
          lockedByOfficerId: result.lockedByOfficerId,
          lockedByOfficerName: officerName,
          loading: false,
        });
      } catch {
        if (!cancelled) {
          setState({ ...INITIAL, loading: false });
        }
      }
    }

    void run();

    function onBeforeUnload() {
      const cid = caseIdRef.current;
      const oid = officerIdRef.current;
      const token = lockTokenRef.current;
      if (cid && oid && token) {
        releaseCaseLockBeacon(cid, oid, token);
      }
    }

    window.addEventListener('beforeunload', onBeforeUnload);

    return () => {
      cancelled = true;
      window.removeEventListener('beforeunload', onBeforeUnload);
      if (heartbeatTimer) clearInterval(heartbeatTimer);
      void releaseCurrent();
    };
  }, [canAcquire, caseId, officerId, releaseCurrent]);

  return {
    ...state,
    readOnlyLock: state.mode === 'readOnly',
    ownsLock: state.mode === 'owner',
    lockToken: state.lockToken,
  };
}
