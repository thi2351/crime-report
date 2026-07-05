import { useCallback, useEffect, useState } from 'react';
import {
  listPendingRoutingRequests,
  type PendingRoutingRequest,
} from '@/features/internal/api/internalCaseApi';

let cachedItems: PendingRoutingRequest[] | null = null;
let inflight: Promise<PendingRoutingRequest[]> | null = null;

function invalidatePendingRoutingCache() {
  cachedItems = null;
  inflight = null;
}

export function usePendingRoutingRequests(enabled: boolean, retryKey = 0) {
  const [items, setItems] = useState<PendingRoutingRequest[]>(cachedItems ?? []);
  const [loading, setLoading] = useState(enabled && cachedItems === null);

  const refresh = useCallback(() => {
    invalidatePendingRoutingCache();
  }, []);

  useEffect(() => {
    if (!enabled) {
      setItems([]);
      setLoading(false);
      return;
    }

    let cancelled = false;

    if (retryKey > 0) {
      invalidatePendingRoutingCache();
    }

    if (cachedItems !== null) {
      setItems(cachedItems);
      setLoading(false);
      return;
    }

    setLoading(true);
    const request = inflight ?? listPendingRoutingRequests();
    inflight = request;

    request
      .then((data) => {
        cachedItems = data;
        inflight = null;
        if (!cancelled) {
          setItems(data);
          setLoading(false);
        }
      })
      .catch(() => {
        inflight = null;
        if (!cancelled) {
          setItems([]);
          setLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [enabled, retryKey]);

  return { items, loading, refresh };
}
