import { useCallback, useEffect, useState } from 'react';
import {
  listDutyShifts,
  type DutyShift,
  type ListDutyShiftsParams,
} from '@/features/internal/api/dutyShiftApi';

export function useUnitDutyShifts(unitId: string | null, filters?: Omit<ListDutyShiftsParams, 'unitId'>) {
  const [shifts, setShifts] = useState<DutyShift[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const refetch = useCallback(async () => {
    if (!unitId) {
      setShifts([]);
      setError(null);
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const rows = await listDutyShifts({ unitId, ...filters });
      setShifts(rows);
    } catch {
      setShifts([]);
      setError('Không thể tải lịch ca trực. Vui lòng thử lại.');
    } finally {
      setLoading(false);
    }
  }, [unitId, filters?.from, filters?.to, filters?.activeOnly]);

  useEffect(() => {
    let cancelled = false;
    void (async () => {
      if (!unitId) {
        if (!cancelled) {
          setShifts([]);
          setError(null);
          setLoading(false);
        }
        return;
      }
      if (!cancelled) {
        setLoading(true);
        setError(null);
      }
      try {
        const rows = await listDutyShifts({ unitId, ...filters });
        if (!cancelled) setShifts(rows);
      } catch {
        if (!cancelled) {
          setShifts([]);
          setError('Không thể tải lịch ca trực. Vui lòng thử lại.');
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [unitId, filters?.from, filters?.to, filters?.activeOnly]);

  return { shifts, loading, error, refetch };
}
