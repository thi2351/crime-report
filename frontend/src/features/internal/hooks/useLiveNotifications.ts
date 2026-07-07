import { useEffect, useRef, useState } from 'react';
import {
  AUTH_SESSION_CHANGED_EVENT,
  getAccessToken,
} from '@/features/auth/authStorage';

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
// CASE_QUEUED), each relayed as its own SSE message — without coalescing, every
// subscriber refetches once per message instead of once per burst.
const EVENT_COALESCE_MILLIS = 300;

/**
 * Subscribes to the backend's SSE live-notifications channel (Story 21.4). Native
 * EventSource can't send an Authorization header, so the access token is passed as a
 * query param instead (the backend's SseTokenQueryParamFilter rewrites it into a real
 * bearer header before the normal JWT resource-server chain runs).
 */
export function useLiveNotifications(onEvent: (event: LiveCaseEvent) => void, enabled: boolean = true): void {
  const onEventRef = useRef(onEvent);
  onEventRef.current = onEvent;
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

    const source = new EventSource(
      `${LIVE_NOTIFICATIONS_PATH}?access_token=${encodeURIComponent(accessToken)}`,
    );

    let debounceTimer: number | null = null;
    let latestEvent: LiveCaseEvent | null = null;

    source.addEventListener('case-event', (message: MessageEvent<string>) => {
      try {
        latestEvent = JSON.parse(message.data) as LiveCaseEvent;
      } catch {
        // Malformed payload — ignore rather than crash the subscriber.
        return;
      }
      if (debounceTimer !== null) {
        window.clearTimeout(debounceTimer);
      }
      debounceTimer = window.setTimeout(() => {
        debounceTimer = null;
        if (latestEvent) onEventRef.current(latestEvent);
      }, EVENT_COALESCE_MILLIS);
    });

    return () => {
      source.close();
      if (debounceTimer !== null) {
        window.clearTimeout(debounceTimer);
      }
    };
  }, [accessToken, enabled]);
}
