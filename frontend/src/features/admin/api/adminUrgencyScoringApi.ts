import { apiClient } from '@/shared/api/apiClient';

const BASE_PATH = '/api/internal/admin/urgency-scoring';

export type UrgencyScoringConfig = {
  thresholdCritical: number;
  thresholdHigh: number;
  thresholdMedium: number;
};

export type UpdateUrgencyScoringConfigRequest = UrgencyScoringConfig;

export function getUrgencyScoringConfig(): Promise<UrgencyScoringConfig> {
  return apiClient<UrgencyScoringConfig>(BASE_PATH);
}

export function updateUrgencyScoringConfig(
  body: UpdateUrgencyScoringConfigRequest,
): Promise<UrgencyScoringConfig> {
  return apiClient<UrgencyScoringConfig>(BASE_PATH, { method: 'PUT', body });
}
