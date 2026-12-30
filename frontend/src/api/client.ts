const TOKEN_KEY = 'nexerp_access_token';
const REFRESH_KEY = 'nexerp_refresh_token';
const TENANT_KEY = 'nexerp_tenant_name';

export const UNAUTHORIZED_EVENT = 'nexerp:unauthorized';

let refreshInFlight: Promise<boolean> | null = null;
let sessionEpoch = 0;

export function getStoredToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function getStoredRefreshToken(): string | null {
  return localStorage.getItem(REFRESH_KEY);
}

export function setStoredSession(token: string, tenantName?: string, refreshToken?: string | null): void {
  localStorage.setItem(TOKEN_KEY, token);
  if (tenantName) {
    localStorage.setItem(TENANT_KEY, tenantName);
  }
  if (refreshToken) {
    localStorage.setItem(REFRESH_KEY, refreshToken);
  }
}

export function getStoredTenantName(): string | null {
  return localStorage.getItem(TENANT_KEY);
}

export function clearStoredSession(): void {
  sessionEpoch++;
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(REFRESH_KEY);
  localStorage.removeItem(TENANT_KEY);
}

export class ApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

async function tryRefreshToken(): Promise<boolean> {
  const refreshToken = getStoredRefreshToken();
  if (!refreshToken) return false;
  const epochAtStart = sessionEpoch;
  if (!refreshInFlight) {
    refreshInFlight = fetch('/api/v1/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken }),
    })
      .then(async (res) => {
        if (!res.ok) return false;
        const data = await res.json();
        // HIGH-16: Do not repopulate localStorage if the user logged out while refresh was in-flight
        if (sessionEpoch !== epochAtStart) return false;
        if (data?.accessToken) {
          setStoredSession(data.accessToken, data.tenant?.name, data.refreshToken);
          return true;
        }
        return false;
      })
      .catch(() => false)
      .finally(() => {
        refreshInFlight = null;
      });
  }
  return refreshInFlight;
}

export async function apiRequest<T>(
  path: string,
  options: RequestInit = {},
  allowRetry = true
): Promise<T> {
  const token = getStoredToken();
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...((options.headers as Record<string, string>) || {}),
  };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  const response = await fetch(path, { ...options, headers });

  if (response.status === 401 && allowRetry && !path.startsWith('/api/v1/auth/')) {
    const refreshed = await tryRefreshToken();
    if (refreshed) {
      return apiRequest<T>(path, options, false);
    }
    clearStoredSession();
    window.dispatchEvent(new Event(UNAUTHORIZED_EVENT));
    throw new ApiError(401, 'Your session has expired. Please sign in again.');
  }

  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    try {
      const err = await response.json();
      if (err?.validationErrors && typeof err.validationErrors === 'object') {
        const details = Object.values(err.validationErrors).join(' • ');
        if (details) message = details;
      } else if (err?.message) {
        message = err.message;
      }
    } catch {
      // ignore JSON parse errors
    }
    if (response.status === 429) {
      const retryAfter = response.headers.get('Retry-After');
      message = retryAfter
        ? `Too many attempts. Please wait ${retryAfter}s and try again.`
        : 'Too many attempts. Please wait a minute and try again.';
    }
    if (response.status === 401 && !path.startsWith('/api/v1/auth/login')) {
      clearStoredSession();
      window.dispatchEvent(new Event(UNAUTHORIZED_EVENT));
    }
    throw new ApiError(response.status, message);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}

export async function apiFetchText(path: string, allowRetry = true): Promise<string> {
  const token = getStoredToken();
  const res = await fetch(path, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });
  if (res.status === 401 && allowRetry && !path.startsWith('/api/v1/auth/')) {
    const refreshed = await tryRefreshToken();
    if (refreshed) {
      return apiFetchText(path, false);
    }
    clearStoredSession();
    window.dispatchEvent(new Event(UNAUTHORIZED_EVENT));
    throw new ApiError(401, 'Your session has expired. Please sign in again.');
  }
  if (!res.ok) {
    throw new ApiError(res.status, `Failed to load document (${res.status})`);
  }
  return res.text();
}
