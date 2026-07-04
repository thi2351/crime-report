import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';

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
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';

const ALL_VALUE = '__all__';

export function CommanderDashboardPage() {
  const { user } = useAuth();
  const allowed =
    user?.roles?.includes('COMMANDER') || user?.roles?.includes('ADMIN');

  const [config, setConfig] = useState<GrafanaEmbedConfig | null>(null);
  const [iframeSrc, setIframeSrc] = useState<string | null>(null);
  const [provinces, setProvinces] = useState<ProvinceItem[]>([]);
  const [wards, setWards] = useState<WardItem[]>([]);
  const [provinceCode, setProvinceCode] = useState<string>(ALL_VALUE);
  const [wardCode, setWardCode] = useState<string>(ALL_VALUE);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const selectedProvince = useMemo(
    () => provinces.find((p) => p.code === provinceCode),
    [provinces, provinceCode],
  );

  const loadDashboard = useCallback(
    async (province?: string, ward?: string) => {
      setLoading(true);
      setError(null);
      try {
        const provinceParam =
          province && province !== ALL_VALUE ? province : undefined;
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
        <Card className="w-full max-w-md">
          <CardHeader>
            <CardTitle>Không có quyền truy cập</CardTitle>
          </CardHeader>
          <CardContent className="space-y-4">
            <p className="text-muted-foreground">
              Bảng điều hành chỉ dành cho chỉ huy và quản trị viên.
            </p>
            <Button variant="outline" asChild>
              <Link to="/internal/cases">Về danh sách vụ việc</Link>
            </Button>
          </CardContent>
        </Card>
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
    <div className="flex h-[calc(100vh-4rem)] flex-col gap-4 p-4">
      <div className="flex flex-wrap items-end gap-4">
        <div>
          <h1 className="text-2xl font-semibold text-primary">Bảng điều hành</h1>
          <p className="text-sm text-muted-foreground">
            Thống kê vụ việc theo phạm vi quản lý của bạn
          </p>
        </div>
        {config?.canChangeProvince && (
          <div className="min-w-[200px]">
            <label className="mb-1 block text-xs text-muted-foreground">Tỉnh/TP</label>
            <Select value={provinceCode} onValueChange={onProvinceChange}>
              <SelectTrigger>
                <SelectValue placeholder="Toàn quốc" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={ALL_VALUE}>Toàn quốc</SelectItem>
                {provinces.map((p) => (
                  <SelectItem key={p.code} value={p.code}>
                    {p.name}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
        )}
        {config?.canChangeWard && selectedProvince && (
          <div className="min-w-[200px]">
            <label className="mb-1 block text-xs text-muted-foreground">Phường/Xã</label>
            <Select value={wardCode} onValueChange={onWardChange}>
              <SelectTrigger>
                <SelectValue placeholder="Cả tỉnh/TP" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={ALL_VALUE}>Cả tỉnh/TP</SelectItem>
                {wards.map((w) => (
                  <SelectItem key={w.code} value={w.code}>
                    {w.name}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
        )}
      </div>

      {error && (
        <Card>
          <CardContent className="flex items-center justify-between py-4">
            <p className="text-destructive">{error}</p>
            <Button variant="outline" onClick={() => void loadDashboard()}>
              Thử lại
            </Button>
          </CardContent>
        </Card>
      )}

      {loading && !iframeSrc && (
        <p className="text-muted-foreground">Đang tải bảng điều hành…</p>
      )}

      {iframeSrc && (
        <iframe
          title="Bảng điều hành"
          src={iframeSrc}
          className="min-h-0 flex-1 rounded-md border bg-background"
          sandbox="allow-scripts allow-same-origin allow-forms"
        />
      )}
    </div>
  );
}
