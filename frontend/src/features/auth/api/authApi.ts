import { apiClient } from '@/shared/api/apiClient';
import type {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
} from '@/shared/api/types';

export function login(request: LoginRequest): Promise<AuthResponse> {
  return apiClient<AuthResponse>('/api/auth/login', {
    method: 'POST',
    body: request,
    auth: false,
  });
}

export function register(request: RegisterRequest): Promise<AuthResponse> {
  return apiClient<AuthResponse>('/api/auth/register', {
    method: 'POST',
    body: request,
    auth: false,
  });
}

export function refresh(refreshToken: string): Promise<AuthResponse> {
  return apiClient<AuthResponse>('/api/auth/refresh', {
    method: 'POST',
    body: { refreshToken },
    auth: false,
  });
}
