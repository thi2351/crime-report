import { useCallback, useEffect, useRef, useState } from 'react';
import {
  listDutyShifts,
  type DutyShift,
  type ListDutyShiftsParams,
} from '@/features/internal/api/dutyShiftApi';

export function useUnitDutyShifts(
  unitId: string | null,
  filters?: Omit<ListDutyShiftsParams, 'unitId'>,
) {
  const [shifts, setShifts] = useState<DutyShift[]>([]);
  const [loading, setLoading] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const hasLoadedRef = useRef(false);
  const prevUnitIdRef = useRef<string | null>(null);

  const fetchShifts = useCallback(async () => {
    if (!unitId) {
      setShifts([]);
      setError(null);
      setLoading(false);
      setRefreshing(false);
      hasLoadedRef.current = false;
      prevUnitIdRef.current = null;
      return;
    }

    if (!hasLoadedRef.current) {
      setLoading(true);
    } else {
      setRefreshing(true);
    }
    setError(null);

    try {
      const rows = await listDutyShifts({ unitId, ...filters });
      setShifts(rows);
      hasLoadedRef.current = true;
    } catch {
      if (!hasLoadedRef.current) {
        setShifts([]);
      }
      setError('Không thể tải lịch ca trực. Vui lòng thử lại.');
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [unitId, filters?.from, filters?.to, filters?.activeOnly]);

  useEffect(() => {
    if (!unitId) {
      setShifts([]);
      setError(null);
      setLoading(false);
      setRefreshing(false);
      hasLoadedRef.current = false;
      prevUnitIdRef.current = null;
      return;
    }

    if (prevUnitIdRef.current !== unitId) {
      hasLoadedRef.current = false;
      prevUnitIdRef.current = unitId;
    }

    if (!hasLoadedRef.current) {
      setLoading(true);
    } else {
      setRefreshing(true);
    }
    setError(null);

    let cancelled = false;
    void listDutyShifts({ unitId, ...filters })
      .then((rows) => {
        if (!cancelled) {
          setShifts(rows);
          hasLoadedRef.current = true;
        }
      })
      .catch(() => {
        if (!cancelled) {
          if (!hasLoadedRef.current) {
            setShifts([]);
          }
          setError('Không thể tải lịch ca trực. Vui lòng thử lại.');
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
          setRefreshing(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [unitId, filters?.from, filters?.to, filters?.activeOnly]);

  return { shifts, loading, refreshing, error, refetch: fetchShifts };
}
