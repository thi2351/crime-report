import { apiClient } from '@/shared/api/apiClient';

const BASE_PATH = '/api/internal/admin/urgency-criteria';

export type UrgencyCriterion = {
  code: string;
  label: string;
  questionText: string;
  weight: number;
  sortOrder: number;
  active: boolean;
  updatedAt: string;
};

export type CreateUrgencyCriterionRequest = {
  code: string;
  label: string;
  questionText: string;
  weight: number;
  sortOrder: number;
  active?: boolean;
};

export type UpdateUrgencyCriterionRequest = {
  label?: string;
  questionText?: string;
  weight?: number;
  sortOrder?: number;
  active?: boolean;
};

export function listUrgencyCriteria(): Promise<UrgencyCriterion[]> {
  return apiClient<UrgencyCriterion[]>(BASE_PATH);
}

export function createUrgencyCriterion(
  body: CreateUrgencyCriterionRequest,
): Promise<UrgencyCriterion> {
  return apiClient<UrgencyCriterion>(BASE_PATH, { method: 'POST', body });
}

export function updateUrgencyCriterion(
  code: string,
  body: UpdateUrgencyCriterionRequest,
): Promise<UrgencyCriterion> {
  return apiClient<UrgencyCriterion>(`${BASE_PATH}/${encodeURIComponent(code)}`, {
    method: 'PATCH',
    body,
  });
}
