import { apiClient } from '@/shared/api/apiClient';
import {
  confirmInternalEvidenceUpload,
  putEvidenceContent,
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
  return apiClient<InitiateInternalEvidenceUploadResponse>(
    `/api/internal/evidences/by-case/${encodeURIComponent(caseId)}/initiate`,
    {
      method: 'POST',
      body: { visibleToCitizen, files },
    },
  );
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
