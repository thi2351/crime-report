export type UserProfile = {
  username: string;
  fullName: string | null;
  phoneNumber: string | null;
  email: string | null;
  address: string | null;
  accountType: string;
  roles: string[];
  permissions: string[];
  scopeLevel: string | null;
  jurisdictionIds: string[] | null;
};

export type AuthResponse = {
  accessToken: string;
  refreshToken: string | null;
  tokenType: string;
  expiresInSeconds: number;
  user: UserProfile;
};

export type LoginRequest = {
  username: string;
  password: string;
};

export type RegisterRequest = {
  username: string;
  email: string;
  password: string;
  fullName: string;
  phoneNumber: string;
  address?: string;
};

export type ProblemDetail = {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  errors?: Array<{ field?: string; code?: string; message?: string }>;
};

export class ApiError extends Error {
  readonly status: number;
  readonly problem: ProblemDetail;

  constructor(status: number, problem: ProblemDetail) {
    super(problem.detail ?? problem.title ?? 'Yêu cầu thất bại');
    this.name = 'ApiError';
    this.status = status;
    this.problem = problem;
  }
}
