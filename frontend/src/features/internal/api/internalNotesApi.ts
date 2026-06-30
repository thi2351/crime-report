import { apiClient } from '@/shared/api/apiClient';

export type CaseNoteSummary = {
  id: string;
  caseId: string;
  currentVersion: number;
  bodyHtml: string;
  editedByUsername: string;
  editedAt: string;
  createdAt: string;
};

export type CaseNoteVersion = {
  version: number;
  bodyHtml: string;
  editedBy: string;
  editedByUsername: string;
  editedAt: string;
};

export async function listCaseNotes(caseId: string): Promise<CaseNoteSummary[]> {
  return apiClient<CaseNoteSummary[]>(
    `/api/internal/report-cases/${encodeURIComponent(caseId)}/notes`,
  );
}

export async function createCaseNote(caseId: string, bodyHtml: string): Promise<CaseNoteSummary> {
  return apiClient<CaseNoteSummary>(
    `/api/internal/report-cases/${encodeURIComponent(caseId)}/notes`,
    { method: 'POST', body: { bodyHtml } },
  );
}

export async function updateCaseNote(
  caseId: string,
  noteId: string,
  bodyHtml: string,
): Promise<CaseNoteSummary> {
  return apiClient<CaseNoteSummary>(
    `/api/internal/report-cases/${encodeURIComponent(caseId)}/notes/${encodeURIComponent(noteId)}`,
    { method: 'PUT', body: { bodyHtml } },
  );
}

export async function getCaseNoteVersions(
  caseId: string,
  noteId: string,
): Promise<CaseNoteVersion[]> {
  return apiClient<CaseNoteVersion[]>(
    `/api/internal/report-cases/${encodeURIComponent(caseId)}/notes/${encodeURIComponent(noteId)}/versions`,
  );
}
