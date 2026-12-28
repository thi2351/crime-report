import { apiClient } from '@/shared/api/apiClient';

const BASE_PATH = '/api/internal/admin/categories';

export type UrgencyLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export const URGENCY_LEVELS: UrgencyLevel[] = [
  'LOW',
  'MEDIUM',
  'HIGH',
  'CRITICAL',
];

export type AdminCategory = {
  id: string;
  code: string;
  name: string;
  description: string | null;
  defaultUrgencyLevel: UrgencyLevel;
  baseUrgencyScore: number;
  defaultDepartmentType: string;
  active: boolean;
  enabledCriterionCodes: string[];
  createdAt: string;
  updatedAt: string;
  deletedAt: string | null;
};

export type CreateCategoryRequest = {
  code: string;
  name: string;
  description?: string;
  defaultUrgencyLevel: UrgencyLevel;
  baseUrgencyScore?: number;
  defaultDepartmentType: string;
  active?: boolean;
  enabledCriterionCodes?: string[];
};

export type UpdateCategoryRequest = Partial<
  Omit<CreateCategoryRequest, 'code'>
>;

export function listCategories(): Promise<AdminCategory[]> {
  return apiClient<AdminCategory[]>(BASE_PATH);
}

export function createCategory(
  body: CreateCategoryRequest,
): Promise<AdminCategory> {
  return apiClient<AdminCategory>(BASE_PATH, { method: 'POST', body });
}

export function updateCategory(
  id: string,
  body: UpdateCategoryRequest,
): Promise<AdminCategory> {
  return apiClient<AdminCategory>(`${BASE_PATH}/${id}`, {
    method: 'PATCH',
    body,
  });
}
