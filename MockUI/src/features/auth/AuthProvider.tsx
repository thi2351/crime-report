import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useState,
  type ReactNode,
} from 'react';

import * as authApi from '@/features/auth/api/authApi';
import {
  clearSession,
  getAccessToken,
  getStoredUser,
  resolvePostLoginRoute,
  saveSession,
} from '@/features/auth/authStorage';
import type {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  UserProfile,
} from '@/shared/api/types';

type AuthContextValue = {
  user: UserProfile | null;
  isAuthenticated: boolean;
  login: (request: LoginRequest) => Promise<string>;
  register: (request: RegisterRequest) => Promise<string>;
  logout: () => void;
};

const AuthContext = createContext<AuthContextValue | null>(null);

function persistAuth(response: AuthResponse): string {
  saveSession(response.accessToken, response.refreshToken, response.user);
  return resolvePostLoginRoute(response.user);
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(() => {
    if (getAccessToken()) {
      const stored = getStoredUser();
      if (!stored) {
        clearSession();
      }
      return stored;
    }
    return null;
  });

  const login = useCallback(async (request: LoginRequest) => {
    const response = await authApi.login(request);
    const route = persistAuth(response);
    setUser(response.user);
    return route;
  }, []);

  const register = useCallback(async (request: RegisterRequest) => {
    const response = await authApi.register(request);
    const route = persistAuth(response);
    setUser(response.user);
    return route;
  }, []);

  const logout = useCallback(() => {
    clearSession();
    setUser(null);
  }, []);

  const value = useMemo(
    () => ({
      user,
      isAuthenticated: user !== null && getAccessToken() !== null,
      login,
      register,
      logout,
    }),
    [user, login, register, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return context;
}
