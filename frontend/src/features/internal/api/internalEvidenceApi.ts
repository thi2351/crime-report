import { apiClient } from '@/shared/api/apiClient';
import {
  confirmInternalEvidenceUpload,
  putEvidenceContent,
  readEvidenceId,
  type ConfirmEvidenceUploadResponse,
} from '@/features/evidence/api/evidenceApi';

export type InternalEvidenceFileMetadata = {
  fileName: string;
  mimeType: string;
  fileSize: number;
};

export type InitiateInternalEvidenceUploadResponse = {
  uploadUrls: { evidenceId: string; uploadUrl: string }[];
};

export async function initiateInternalEvidenceUpload(
  caseId: string,
  visibleToCitizen: boolean,
  files: InternalEvidenceFileMetadata[],
): Promise<InitiateInternalEvidenceUploadResponse> {
  const raw = await apiClient<{
    uploadUrls: { friendlyEvidenceId: string; uploadUrl: string }[];
  }>(`/api/internal/evidences/by-case/${encodeURIComponent(caseId)}/initiate`, {
    method: 'POST',
    body: { visibleToCitizen, files },
  });
  return {
    uploadUrls: raw.uploadUrls.map((u) => ({
      evidenceId: readEvidenceId(u),
      uploadUrl: u.uploadUrl,
    })),
  };
}

export async function uploadInternalEvidenceContent(
  uploadUrl: string,
  file: File,
  evidenceId: string,
  signal?: AbortSignal,
): Promise<ConfirmEvidenceUploadResponse> {
  await putEvidenceContent(uploadUrl, file, signal);
  return confirmInternalEvidenceUpload(evidenceId);
}
