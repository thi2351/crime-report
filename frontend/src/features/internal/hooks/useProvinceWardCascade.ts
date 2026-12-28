import { useEffect, useState } from 'react';

import {
  listProvinces,
  listWards,
  type ProvinceItem,
  type WardItem,
} from '@/features/report-case/api/locationApi';

/**
 * Loads provinces once enabled, and the wards of the selected province.
 * The page owns the selected codes. Wards are empty while no known province is selected,
 * and responses for a previous selection are ignored.
 */
export function useProvinceWardCascade(enabled: boolean, provinceCode: string) {
  const [provinces, setProvinces] = useState<ProvinceItem[]>([]);
  const [wards, setWards] = useState<WardItem[]>([]);

  const selectedProvince = provinces.find((province) => province.code === provinceCode);
  const selectedProvinceId = selectedProvince?.id;

  useEffect(() => {
    if (!enabled) return;
    let cancelled = false;
    listProvinces()
      .then((data) => {
        if (!cancelled) setProvinces(data);
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [enabled]);

  useEffect(() => {
    if (selectedProvinceId === undefined) {
      setWards([]);
      return;
    }
    let cancelled = false;
    listWards(selectedProvinceId)
      .then((data) => {
        if (!cancelled) setWards(data);
      })
      .catch(() => {
        if (!cancelled) setWards([]);
      });
    return () => {
      cancelled = true;
    };
  }, [selectedProvinceId]);

  return { provinces, wards, selectedProvince };
}
