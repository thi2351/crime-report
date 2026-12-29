import { useEffect, useRef, useState } from 'react';
import {
  AUTH_SESSION_CHANGED_EVENT,
  getAccessToken,
} from '@/features/auth/authStorage';
import { refreshAccessToken } from '@/shared/api/apiClient';

export type LiveCaseEvent = {
  id: string;
  caseId: string;
  eventType: string;
  createdAt: string;
  provinceCode?: string;
  wardCode?: string;
};

const LIVE_NOTIFICATIONS_PATH = '/api/internal/live-notifications';
// A single case action can emit several case_events rows (e.g. CASE_CREATED +
// CASE_QUEUED), each relayed as its own SSE message. Coalesce by caseId so a
// burst still refetches once per case, and a later event for another case does
// not drop the open case notice.
const EVENT_COALESCE_MILLIS = 300;
// nginx returns 502 while the backend restarts. EventSource treats that HTTP
// failure as fatal and stays CLOSED, so the hook opens a new stream itself.
const RECONNECT_DELAY_MILLIS = 1000;
// Access tokens last 15 minutes. Reconnect with a freshly refreshed token before
// the SSE URL's query param expires.
const TOKEN_REFRESH_INTERVAL_MILLIS = 11 * 60 * 1000;
const TOKEN_STALE_BUFFER_MILLIS = 60_000;

function readJwtExpMillis(token: string): number | null {
  const parts = token.split('.');
  if (parts.length < 2) return null;
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padding = base64.length % 4 === 0 ? '' : '='.repeat(4 - (base64.length % 4));
    const payload = JSON.parse(atob(base64 + padding)) as { exp?: unknown };
    return typeof payload.exp === 'number' ? payload.exp * 1000 : null;
  } catch {
    return null;
  }
}

function tokenMayBeStale(token: string | null): boolean {
  if (!token) return true;
  const exp = readJwtExpMillis(token);
  if (exp == null) return true;
  return Date.now() >= exp - TOKEN_STALE_BUFFER_MILLIS;
}

/**
 * Subscribes to the backend's SSE live-notifications channel (Story 21.4). Native
 * EventSource can't send an Authorization header, so the access token is passed as a
 * query param instead (the backend's SseTokenQueryParamFilter rewrites it into a real
 * bearer header before the normal JWT resource-server chain runs).
 *
 * After a dropped connection, the stream reconnects. The first open does not refetch.
 * The next open after an error calls `onReconnect` once so the page can reload current
 * API data. Missed events are not replayed. Each `connect()` reads the latest stored
 * access token so a refreshed session is not stuck on the token captured at mount.
 */
export function useLiveNotifications(
  onEvent: (event: LiveCaseEvent) => void,
  enabled: boolean = true,
  onReconnect?: () => void,
): void {
  const onEventRef = useRef(onEvent);
  onEventRef.current = onEvent;
  const onReconnectRef = useRef(onReconnect);
  onReconnectRef.current = onReconnect;
  const [accessToken, setAccessToken] = useState<string | null>(() => getAccessToken());

  useEffect(() => {
    function handleSessionChanged() {
      setAccessToken(getAccessToken());
    }

    window.addEventListener(AUTH_SESSION_CHANGED_EVENT, handleSessionChanged);
    return () => {
      window.removeEventListener(AUTH_SESSION_CHANGED_EVENT, handleSessionChanged);
    };
  }, []);

  useEffect(() => {
    if (!enabled) return;
    if (!accessToken) return;

    let source: EventSource | null = null;
    let debounceTimer: number | null = null;
    let reconnectTimer: number | null = null;
    let refreshTimer: number | null = null;
    const pendingByCaseId = new Map<string, LiveCaseEvent>();
    let sawError = false;
    let stopped = false;
    let reconnecting = false;

    function closeSource() {
      source?.close();
      source = null;
    }

    function connect() {
      if (stopped) return;
      const token = getAccessToken();
      if (!token) {
        stopped = true;
        closeSource();
        return;
      }

      closeSource();
      source = new EventSource(
        `${LIVE_NOTIFICATIONS_PATH}?access_token=${encodeURIComponent(token)}`,
      );

      source.addEventListener('open', () => {
        if (!sawError) return;
        sawError = false;
        onReconnectRef.current?.();
      });

      source.addEventListener('error', () => {
        sawError = true;
        if (stopped || !source || source.readyState !== EventSource.CLOSED) return;
        closeSource();
        if (reconnectTimer !== null) return;
        reconnectTimer = window.setTimeout(() => {
          reconnectTimer = null;
          void reconnectAfterClosed();
        }, RECONNECT_DELAY_MILLIS);
      });

      source.addEventListener('case-event', (message: MessageEvent<string>) => {
        let parsed: LiveCaseEvent;
        try {
          parsed = JSON.parse(message.data) as LiveCaseEvent;
        } catch {
          // Malformed payload — ignore rather than crash the subscriber.
          return;
        }
        pendingByCaseId.set(parsed.caseId, parsed);
        if (debounceTimer !== null) {
          window.clearTimeout(debounceTimer);
        }
        debounceTimer = window.setTimeout(() => {
          debounceTimer = null;
          const events = Array.from(pendingByCaseId.values());
          pendingByCaseId.clear();
          for (const event of events) onEventRef.current(event);
        }, EVENT_COALESCE_MILLIS);
      });
    }

    async function ensureFreshToken(): Promise<string | null> {
      const current = getAccessToken();
      if (!tokenMayBeStale(current)) {
        return current;
      }
      const refreshed = await refreshAccessToken();
      return refreshed ?? getAccessToken();
    }

    async function reconnectAfterClosed() {
      if (stopped || reconnecting) return;
      reconnecting = true;
      try {
        const token = await ensureFreshToken();
        if (stopped) return;
        if (!token) {
          stopped = true;
          closeSource();
          return;
        }
        connect();
      } finally {
        reconnecting = false;
      }
    }

    async function refreshAndReconnect() {
      if (stopped || reconnecting) return;
      reconnecting = true;
      try {
        const refreshed = await refreshAccessToken();
        if (stopped) return;
        const token = refreshed ?? getAccessToken();
        if (!token) {
          stopped = true;
          closeSource();
          return;
        }
        connect();
      } finally {
        reconnecting = false;
      }
    }

    connect();
    refreshTimer = window.setInterval(() => {
      void refreshAndReconnect();
    }, TOKEN_REFRESH_INTERVAL_MILLIS);

    return () => {
      stopped = true;
      closeSource();
      if (debounceTimer !== null) {
        window.clearTimeout(debounceTimer);
      }
      if (reconnectTimer !== null) {
        window.clearTimeout(reconnectTimer);
      }
      if (refreshTimer !== null) {
        window.clearInterval(refreshTimer);
      }
    };
  }, [accessToken, enabled]);
}
