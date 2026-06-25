import { ApiError, type ProblemDetail } from '@/shared/api/types';
import {
  clearSession,
  getAccessToken,
  getRefreshToken,
  saveSession,
} from '@/features/auth/authStorage';

type RequestOptions = Omit<RequestInit, 'body'> & {
  body?: unknown;
  auth?: boolean;
};

// ── Token refresh ─────────────────────────────────────────────────────────────
// Single in-flight refresh promise shared across all concurrent callers so we
// don't fire multiple /api/auth/refresh requests at the same time.
let _refreshPromise: Promise<string | null> | null = null;

function redirectToLogin(): void {
  clearSession();
  // Only redirect if not already on the login page to avoid redirect loops.
  if (!window.location.pathname.startsWith('/login')) {
    window.location.replace('/login?session=expired');
  }
}

async function refreshAccessToken(): Promise<string | null> {
  const rt = getRefreshToken();
  if (!rt) {
    redirectToLogin();
    return null;
  }
  try {
    const res = await fetch('/api/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: rt }),
    });
    if (!res.ok) {
      redirectToLogin();
      return null;
    }
    const data = await res.json();
    saveSession(data.accessToken, data.refreshToken ?? null, data.user);
    return data.accessToken as string;
  } catch {
    redirectToLogin();
    return null;
  }
}

function getOrRefreshToken(): Promise<string | null> {
  if (!_refreshPromise) {
    _refreshPromise = refreshAccessToken().finally(() => {
      _refreshPromise = null;
    });
  }
  return _refreshPromise;
}

// ── Core client ───────────────────────────────────────────────────────────────

async function parseProblem(response: Response): Promise<ProblemDetail> {
  try {
    const data = (await response.json()) as ProblemDetail;
    return data ?? { status: response.status };
  } catch {
    return { status: response.status, detail: response.statusText };
  }
}

function buildHeaders(
  token: string | null,
  hasBody: boolean,
  extra?: HeadersInit,
): Headers {
  const h = new Headers(extra);
  if (hasBody) h.set('Content-Type', 'application/json');
  if (token) h.set('Authorization', `Bearer ${token}`);
  return h;
}

/** Authenticated fetch with one 401 → refresh → retry (for non-JSON bodies such as evidence PUT). */
export async function authorizedFetch(
  path: string,
  options: Omit<RequestInit, 'headers'> & { headers?: HeadersInit; auth?: boolean } = {},
): Promise<Response> {
  const { auth = true, headers, ...rest } = options;
  const hasJsonBody =
    rest.body !== undefined &&
    typeof rest.body === 'string' &&
    !(headers instanceof Headers
      ? headers.has('Content-Type')
      : Array.isArray(headers)
        ? headers.some(([k]) => k.toLowerCase() === 'content-type')
        : headers && 'Content-Type' in headers);

  let token = auth ? getAccessToken() : null;
  let response = await fetch(path, {
    ...rest,
    headers: buildHeaders(token, hasJsonBody, headers),
  });

  if (response.status === 401 && auth) {
    token = await getOrRefreshToken();
    if (token) {
      response = await fetch(path, {
        ...rest,
        headers: buildHeaders(token, hasJsonBody, headers),
      });
    }
  }

  return response;
}

export async function apiClient<T>(
  path: string,
  options: RequestOptions = {},
): Promise<T> {
  const { body, auth = true, headers, ...rest } = options;
  const serializedBody = body !== undefined ? JSON.stringify(body) : undefined;

  const response = await fetch(path, {
    ...rest,
    headers: buildHeaders(
      auth ? getAccessToken() : null,
      body !== undefined,
      headers,
    ),
    body: serializedBody,
  });

  // ── Auto-refresh on 401 ───────────────────────────────────────────────────
  if (response.status === 401 && auth) {
    const newToken = await getOrRefreshToken();
    if (newToken) {
      const retry = await fetch(path, {
        ...rest,
        headers: buildHeaders(newToken, body !== undefined, headers),
        body: serializedBody,
      });
      if (!retry.ok) {
        throw new ApiError(retry.status, await parseProblem(retry));
      }
      if (retry.status === 204) return undefined as T;
      return (await retry.json()) as T;
    }
    // Refresh failed — let the 401 propagate so the UI can redirect to login
  }

  if (!response.ok) {
    const problem = await parseProblem(response);
    throw new ApiError(response.status, problem);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}
