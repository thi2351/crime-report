import { getAccessToken } from '@/features/auth/authStorage';
import { apiClient } from '@/shared/api/apiClient';

export type GrafanaEmbedConfig = {
  iframeBasePath: string;
  dashboardUid: string;
  dashboardSlug: string;
  provinceId: string;
  wardId: string;
  canChangeProvince: boolean;
  canChangeWard: boolean;
  iframePath: string;
};

export type GrafanaEmbedSessionRequest = {
  provinceId?: string;
  wardId?: string;
};

export function getGrafanaEmbedConfig(
  provinceId?: string,
  wardId?: string,
): Promise<GrafanaEmbedConfig> {
  const params = new URLSearchParams();
  if (provinceId) params.set('provinceId', provinceId);
  if (wardId) params.set('wardId', wardId);
  const query = params.toString();
  const path = query
    ? `/api/internal/dashboard/grafana-embed-config?${query}`
    : '/api/internal/dashboard/grafana-embed-config';
  return apiClient<GrafanaEmbedConfig>(path);
}

/** Sets HttpOnly GRAFANA_PROXY cookie scoped to the proxy path (credentials required). */
export async function establishGrafanaProxySession(
  body: GrafanaEmbedSessionRequest = {},
): Promise<void> {
  const token = getAccessToken();
  const response = await fetch('/api/internal/dashboard/grafana-session', {
    method: 'POST',
    credentials: 'include',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify(body),
  });
  if (!response.ok) {
    throw new Error(`Grafana session failed: ${response.status}`);
  }
}
