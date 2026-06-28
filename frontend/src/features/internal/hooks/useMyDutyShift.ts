import { useEffect, useState } from 'react';
import { getMyDutyShift, type DutyShiftMe } from '@/features/internal/api/internalCaseApi';

const OFF_DUTY: DutyShiftMe = {
  onDuty: false,
  unitId: null,
  unitName: null,
  wardCode: null,
  shiftEndsAt: null,
};

export function useMyDutyShift() {
  const [duty, setDuty] = useState<DutyShiftMe | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    getMyDutyShift()
      .then((shift) => {
        if (!cancelled) setDuty(shift);
      })
      .catch(() => {
        if (!cancelled) setDuty(OFF_DUTY);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  return { duty, loading };
}
