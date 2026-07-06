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

    source.addEventListener('case-event', (message: MessageEvent<string>) => {
      try {
        const parsed = JSON.parse(message.data) as LiveCaseEvent;
        onEventRef.current(parsed);
      } catch {
        // Malformed payload — ignore rather than crash the subscriber.
      }
    });

    return () => {
      source.close();
    };
  }, [accessToken, enabled]);
}
