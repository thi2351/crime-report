import { useCallback, useEffect, useMemo, useState } from 'react';

import { useAuth } from '@/features/auth/AuthProvider';
import {
  establishGrafanaProxySession,
  getGrafanaEmbedConfig,
  type GrafanaEmbedConfig,
} from '@/features/internal/api/dashboardApi';
import {
  listProvinces,
  listWards,
  type ProvinceItem,
  type WardItem,
} from '@/features/report-case/api/locationApi';
import {
  AppAlert,
  AppButton,
  AppEmptyState,
  AppLoadingState,
  AppPageHeader,
  AppSectionCard,
  AppSelect,
} from '@/shared/components/app';

const ALL_VALUE = '__all__';

export function CommanderDashboardPage() {
  const { user } = useAuth();
  const allowed = user?.roles?.includes('COMMANDER') || user?.roles?.includes('ADMIN');

  const [config, setConfig] = useState<GrafanaEmbedConfig | null>(null);
  const [iframeSrc, setIframeSrc] = useState<string | null>(null);
  const [provinces, setProvinces] = useState<ProvinceItem[]>([]);
  const [wards, setWards] = useState<WardItem[]>([]);
  const [provinceCode, setProvinceCode] = useState<string>(ALL_VALUE);
  const [wardCode, setWardCode] = useState<string>(ALL_VALUE);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const selectedProvince = useMemo(
    () => provinces.find((province) => province.code === provinceCode),
    [provinces, provinceCode],
  );

  const loadDashboard = useCallback(
    async (province?: string, ward?: string) => {
      setLoading(true);
      setError(null);
      try {
        const provinceParam = province && province !== ALL_VALUE ? province : undefined;
        const wardParam = ward && ward !== ALL_VALUE ? ward : undefined;
        const embedConfig = await getGrafanaEmbedConfig(provinceParam, wardParam);
        await establishGrafanaProxySession({
          provinceId: embedConfig.provinceId || undefined,
          wardId: embedConfig.wardId || undefined,
        });
        setConfig(embedConfig);
        setIframeSrc(embedConfig.iframePath);
        if (!embedConfig.canChangeProvince) {
          setProvinceCode(embedConfig.provinceId || ALL_VALUE);
        }
        if (!embedConfig.canChangeWard) {
          setWardCode(embedConfig.wardId || ALL_VALUE);
        }
      } catch {
        setError('Không thể tải bảng điều hành. Vui lòng thử lại.');
      } finally {
        setLoading(false);
      }
    },
    [],
  );

  useEffect(() => {
    if (!allowed) return;
    void listProvinces().then(setProvinces).catch(() => {});
    void loadDashboard();
  }, [allowed, loadDashboard]);

  useEffect(() => {
    if (!config?.canChangeWard || !selectedProvince) {
      setWards([]);
      return;
    }
    void listWards(selectedProvince.id)
      .then(setWards)
      .catch(() => setWards([]));
  }, [config?.canChangeWard, selectedProvince]);

  if (!allowed) {
    return (
      <div className="flex min-h-[50vh] items-center justify-center p-4">
        <div className="w-full max-w-md">
          <AppSectionCard title="Không có quyền truy cập">
            <AppEmptyState
              title="Bảng điều hành chỉ dành cho chỉ huy và quản trị viên."
              description="Tài khoản hiện tại không có quyền xem dashboard điều phối."
            />
            <div className="mt-2">
              <AppButton variant="outlined" href="/internal/cases">
                Về danh sách vụ việc
              </AppButton>
            </div>
          </AppSectionCard>
        </div>
      </div>
    );
  }

  const onProvinceChange = (value: string) => {
    setProvinceCode(value);
    setWardCode(ALL_VALUE);
    void loadDashboard(value === ALL_VALUE ? undefined : value, undefined);
  };

  const onWardChange = (value: string) => {
    setWardCode(value);
    const province = provinceCode === ALL_VALUE ? undefined : provinceCode;
    const ward = value === ALL_VALUE ? undefined : value;
    void loadDashboard(province, ward);
  };

  return (
    <div className="flex h-[calc(100vh-3.5rem)] flex-col px-4 py-4">
      <AppPageHeader
        title="Bảng điều hành"
        subtitle="Thống kê vụ việc theo phạm vi quản lý của bạn"
      />

      <div className="mt-4 flex flex-wrap items-end gap-4">
        {config?.canChangeProvince ? (
          <div className="min-w-[220px] max-w-sm">
            <AppSelect
              label="Tỉnh/TP"
              value={provinceCode}
              onChange={onProvinceChange}
              options={[
                { value: ALL_VALUE, label: 'Toàn quốc' },
                ...provinces.map((province) => ({
                  value: province.code,
                  label: province.name,
                })),
              ]}
            />
          </div>
        ) : null}

        {config?.canChangeWard && selectedProvince ? (
          <div className="min-w-[220px] max-w-sm">
            <AppSelect
              label="Phường/Xã"
              value={wardCode}
              onChange={onWardChange}
              options={[
                { value: ALL_VALUE, label: 'Cả tỉnh/TP' },
                ...wards.map((ward) => ({
                  value: ward.code,
                  label: ward.name,
                })),
              ]}
            />
          </div>
        ) : null}
      </div>

      {error ? (
        <div className="mt-4">
          <AppAlert severity="error">
            {error}{' '}
            <AppButton variant="text" color="error" onClick={() => void loadDashboard()}>
              Thử lại
            </AppButton>
          </AppAlert>
        </div>
      ) : null}

      {loading && !iframeSrc ? (
        <div className="mt-6">
          <AppLoadingState message="Đang tải bảng điều hành…" />
        </div>
      ) : null}

      {iframeSrc ? (
        <div className="mt-4 min-h-0 flex-1 overflow-hidden rounded-xl border border-border bg-card">
          <iframe
            title="Bảng điều hành"
            src={iframeSrc}
            className="min-h-0 h-full w-full border-0 bg-background"
            sandbox="allow-scripts allow-same-origin allow-forms"
          />
        </div>
      ) : null}
    </div>
  );
}
