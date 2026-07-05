import { apiClient } from '@/shared/api/apiClient';
import type { PoliceUnitSummary } from '@/features/internal/api/internalCaseApi';

export type DutyShiftRole = 'DUTY_OFFICER' | 'INVESTIGATOR';

export type DutyShift = {
  id: string;
  userId: string;
  officerDisplayName: string;
  unitId: string;
  roleOnDuty: DutyShiftRole | string;
  provinceCode: string | null;
  wardCode: string | null;
  startsAt: string;
  endsAt: string;
  activeNow: boolean;
  openCaseCount: number;
};

export type DispatchMatrixOfficer = {
  userId: string;
  displayName: string;
  roleOnDuty: string;
  shiftId: string;
  startsAt: string;
  endsAt: string;
  openCaseCount: number;
  activeNow: boolean;
};

export type DispatchMatrix = {
  unitId: string;
  unitName: string;
  at: string;
  officers: DispatchMatrixOfficer[];
};

export type ListDutyShiftsParams = {
  unitId: string;
  from?: string;
  to?: string;
  activeOnly?: boolean;
};

export type CreateDutyShiftBody = {
  userId: string;
  roleOnDuty: DutyShiftRole;
  startsAt: string;
  endsAt: string;
};

export type UpdateDutyShiftBody = {
  startsAt: string;
  endsAt: string;
};

function buildDutyShiftQuery(params: Omit<ListDutyShiftsParams, 'unitId'>): string {
  const search = new URLSearchParams();
  if (params.from) search.set('from', params.from);
  if (params.to) search.set('to', params.to);
  if (params.activeOnly) search.set('activeOnly', 'true');
  const query = search.toString();
  return query ? `?${query}` : '';
}

export function listDutyShifts(params: ListDutyShiftsParams): Promise<DutyShift[]> {
  const query = buildDutyShiftQuery(params);
  return apiClient<DutyShift[]>(
    `/api/internal/units/${encodeURIComponent(params.unitId)}/duty-shifts${query}`,
  );
}

export function getDispatchMatrix(params: {
  unitId: string;
  at?: string;
}): Promise<DispatchMatrix> {
  const search = new URLSearchParams({ unitId: params.unitId });
  if (params.at) search.set('at', params.at);
  return apiClient<DispatchMatrix>(`/api/internal/dispatch-matrix?${search}`);
}

export function createDutyShift(
  unitId: string,
  body: CreateDutyShiftBody,
): Promise<DutyShift> {
  return apiClient<DutyShift>(
    `/api/internal/units/${encodeURIComponent(unitId)}/duty-shifts`,
    { method: 'POST', body },
  );
}

export function updateDutyShift(
  shiftId: string,
  body: UpdateDutyShiftBody,
): Promise<DutyShift> {
  return apiClient<DutyShift>(`/api/internal/duty-shifts/${encodeURIComponent(shiftId)}`, {
    method: 'PATCH',
    body,
  });
}

export function deleteDutyShift(shiftId: string): Promise<void> {
  return apiClient<void>(`/api/internal/duty-shifts/${encodeURIComponent(shiftId)}`, {
    method: 'DELETE',
  });
}

export function listPoliceUnits(params?: {
  provinceCode?: string | null;
  wardCode?: string | null;
}): Promise<PoliceUnitSummary[]> {
  const search = new URLSearchParams();
  if (params?.provinceCode) search.set('provinceCode', params.provinceCode);
  if (params?.wardCode) search.set('wardCode', params.wardCode);
  const query = search.toString();
  return apiClient<PoliceUnitSummary[]>(
    `/api/internal/police-units${query ? `?${query}` : ''}`,
  );
}
