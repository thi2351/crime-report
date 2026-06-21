import { apiClient } from '@/shared/api/apiClient';
import { getAccessToken } from '@/features/auth/authStorage';

export type ConfirmEvidenceUploadResponse = {
  evidenceId: string;
  uploadStatus: string;
  uploadedAt: string;
};

export type CancelEvidenceUploadResponse = {
  evidenceId: string;
  uploadStatus: string;
};

export type CancelPendingUploadsResponse = {
  cancelledCount: number;
};

function isSameOriginUploadUrl(uploadUrl: string): boolean {
  return uploadUrl.startsWith('/') || uploadUrl.startsWith(window.location.origin);
}

function buildPutHeaders(file: File, uploadUrl: string): HeadersInit {
  const headers: HeadersInit = {
    'Content-Type': file.type || 'application/octet-stream',
  };
  if (isSameOriginUploadUrl(uploadUrl)) {
    const token = getAccessToken();
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }
  }
  return headers;
}

export async function putEvidenceContent(
  uploadUrl: string,
  file: File,
  signal?: AbortSignal,
): Promise<void> {
  const url = isSameOriginUploadUrl(uploadUrl) && uploadUrl.startsWith('/')
    ? uploadUrl
    : uploadUrl;

  const response = await fetch(url, {
    method: 'PUT',
    headers: buildPutHeaders(file, uploadUrl),
    body: file,
    signal,
  });

  if (!response.ok) {
    throw new Error(`PUT failed (${response.status})`);
  }
}

export async function confirmEvidenceUpload(
  evidenceId: string,
): Promise<ConfirmEvidenceUploadResponse> {
  return apiClient<ConfirmEvidenceUploadResponse>(
    `/api/citizen/evidences/${encodeURIComponent(evidenceId)}/confirm-upload`,
    { method: 'POST' },
  );
}

export async function cancelEvidenceUpload(
  evidenceId: string,
): Promise<CancelEvidenceUploadResponse> {
  return apiClient<CancelEvidenceUploadResponse>(
    `/api/citizen/evidences/${encodeURIComponent(evidenceId)}/cancel`,
    { method: 'POST' },
  );
}

export async function cancelPendingUploadsByCaseCode(
  caseCode: string,
  evidenceIds?: string[],
): Promise<CancelPendingUploadsResponse> {
  return apiClient<CancelPendingUploadsResponse>(
    `/api/citizen/evidences/by-case/${encodeURIComponent(caseCode)}/cancel-pending-uploads`,
    {
      method: 'POST',
      body: evidenceIds && evidenceIds.length > 0 ? { evidenceIds } : {},
    },
  );
}

export async function uploadEvidenceContent(
  uploadUrl: string,
  file: File,
  evidenceId: string,
  signal?: AbortSignal,
): Promise<ConfirmEvidenceUploadResponse> {
  await putEvidenceContent(uploadUrl, file, signal);
  return confirmEvidenceUpload(evidenceId);
}
