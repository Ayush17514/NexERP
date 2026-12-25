import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import {
  UNAUTHORIZED_EVENT,
  apiRequest,
  clearStoredSession,
  getStoredRefreshToken,
  getStoredTenantName,
  getStoredToken,
  setStoredSession,
} from '../api/client';
import type { AuthResponse, AuthenticatedUser } from '../types';

interface AuthContextValue {
  user: AuthenticatedUser | null;
  tenantName: string | null;
  loading: boolean;
  login: (tenantSlug: string, email: string, password: string) => Promise<void>;
  register: (payload: {
    organizationName: string;
    organizationSlug: string;
    ownerFirstName: string;
    ownerLastName: string;
    ownerEmail: string;
    ownerPassword: string;
    selectedModules?: string[];
    currency?: string;
  }) => Promise<void>;
  logout: () => void;
  refreshMe: () => Promise<void>;
  hasPermission: (code: string) => boolean;
  hasModule: (code: string) => boolean;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthenticatedUser | null>(null);
  const [tenantName, setTenantName] = useState<string | null>(getStoredTenantName());
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const onUnauthorized = () => {
      setUser(null);
      setTenantName(null);
    };
    window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
  }, []);

  useEffect(() => {
    const token = getStoredToken();
    if (!token) {
      setLoading(false);
      return;
    }
    apiRequest<AuthenticatedUser>('/api/v1/auth/me')
      .then((me) => setUser(me))
      .catch(() => {
        clearStoredSession();
        setUser(null);
      })
      .finally(() => setLoading(false));
  }, []);

  const applyAuth = (res: AuthResponse & { refreshToken?: string | null }) => {
    setStoredSession(res.accessToken, res.tenant.name, res.refreshToken);
    setTenantName(res.tenant.name);
    setUser({
      userId: res.user.id,
      tenantId: res.tenant.id,
      tenantSlug: res.tenant.slug,
      email: res.user.email,
      roles: res.roles,
      permissions: res.permissions,
    });
  };

  const login = async (tenantSlug: string, email: string, password: string) => {
    const res = await apiRequest<AuthResponse & { refreshToken?: string | null }>('/api/v1/auth/login', {
      method: 'POST',
      body: JSON.stringify({ tenantSlug, email, password }),
    });
    applyAuth(res);
    await refreshMe();
  };

  const register = async (payload: {
    organizationName: string;
    organizationSlug: string;
    ownerFirstName: string;
    ownerLastName: string;
    ownerEmail: string;
    ownerPassword: string;
    selectedModules?: string[];
    currency?: string;
  }) => {
    const res = await apiRequest<AuthResponse & { refreshToken?: string | null }>('/api/v1/tenants/register', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    applyAuth(res);
    await refreshMe();
  };

  const refreshMe = async () => {
    const me = await apiRequest<AuthenticatedUser>('/api/v1/auth/me');
    setUser(me);
  };

  const logout = () => {
    const refreshToken = getStoredRefreshToken();
    if (refreshToken) {
      fetch('/api/v1/auth/logout', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken }),
      }).catch(() => {});
    }
    clearStoredSession();
    setUser(null);
    setTenantName(null);
  };

  const hasPermission = (code: string) => {
    return user?.permissions.includes(code) ?? false;
  };

  const hasModule = (code: string) => {
    if (code === 'PLATFORM') return true;
    if (!user?.activeModules) return false; // fail-closed until live entitlements load
    return user.activeModules.includes(code);
  };

  return (
    <AuthContext.Provider value={{ user, tenantName, loading, login, register, logout, refreshMe, hasPermission, hasModule }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
