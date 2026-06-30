import { ApiError } from '@/shared/api/types';

export function apiProblemMessage(err: ApiError): string | null {
  const fromErrors = err.problem.errors?.find((e) => e.message)?.message;
  if (fromErrors) return fromErrors;
  if (err.problem.detail) return err.problem.detail;
  return null;
}

export function apiErrorMessage(err: unknown, fallback: string): string {
  if (err instanceof ApiError) {
    return apiProblemMessage(err) ?? fallback;
  }
  return fallback;
}
