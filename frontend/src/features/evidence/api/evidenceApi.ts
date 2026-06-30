import { apiClient, authorizedFetch } from '@/shared/api/apiClient';

/** Backend JSON field; UI code uses {@link readEvidenceId}. */
export type EvidenceIdWire = {
  evidenceId?: string;
  friendlyEvidenceId?: string;
};

export function readEvidenceId(raw: EvidenceIdWire): string {
  return raw.evidenceId ?? raw.friendlyEvidenceId ?? '';
}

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

const LOCAL_EVIDENCE_PUT_PATH =
  /^\/api\/(citizen|internal)\/(evidences|closure-attachments)\/[^/]+\/content$/;

/** Local storage PUT goes through the app origin (/api proxy); S3 presigned stays absolute. */
function resolveEvidencePutTarget(uploadUrl: string): { url: string; attachJwt: boolean } {
  if (uploadUrl.startsWith('/')) {
    return { url: uploadUrl, attachJwt: LOCAL_EVIDENCE_PUT_PATH.test(uploadUrl) };
  }

  try {
    const parsed = new URL(uploadUrl);
    if (LOCAL_EVIDENCE_PUT_PATH.test(parsed.pathname)) {
      return { url: parsed.pathname, attachJwt: true };
    }
  } catch {
    // use uploadUrl as-is below
  }

  return { url: uploadUrl, attachJwt: false };
}

export class EvidencePutError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
    this.name = 'EvidencePutError';
  }
}

export class EvidenceNetworkError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'EvidenceNetworkError';
  }
}

export async function putEvidenceContent(
  uploadUrl: string,
  file: File,
  signal?: AbortSignal,
): Promise<void> {
  const { url, attachJwt } = resolveEvidencePutTarget(uploadUrl);

  let response: Response;
  try {
    response = attachJwt
      ? await authorizedFetch(url, {
          method: 'PUT',
          headers: { 'Content-Type': file.type || 'application/octet-stream' },
          body: file,
          signal,
        })
      : await fetch(url, {
          method: 'PUT',
          headers: { 'Content-Type': file.type || 'application/octet-stream' },
          body: file,
          signal,
        });
  } catch (err) {
    if (err instanceof Error && err.name === 'AbortError') {
      throw err;
    }
    const isS3 = url.startsWith('http') && !attachJwt;
    throw new EvidenceNetworkError(
      isS3
        ? 'Không tải được lên S3 (thường do CORS bucket). Kiểm tra AllowedOrigins có http://localhost:3000 và AllowedMethods có PUT.'
        : 'Không kết nối được máy chủ tải tệp.',
    );
  }

  if (!response.ok) {
    throw new EvidencePutError(response.status, `PUT failed (${response.status})`);
  }
}

export async function confirmEvidenceUpload(
  evidenceId: string,
): Promise<ConfirmEvidenceUploadResponse> {
  const raw = await apiClient<ConfirmEvidenceUploadResponse & EvidenceIdWire>(
    `/api/citizen/evidences/${encodeURIComponent(evidenceId)}/confirm-upload`,
    { method: 'POST' },
  );
  return { ...raw, evidenceId: readEvidenceId(raw) };
}

export async function confirmInternalEvidenceUpload(
  evidenceId: string,
): Promise<ConfirmEvidenceUploadResponse> {
  const raw = await apiClient<ConfirmEvidenceUploadResponse & EvidenceIdWire>(
    `/api/internal/evidences/${encodeURIComponent(evidenceId)}/confirm-upload`,
    { method: 'POST' },
  );
  return { ...raw, evidenceId: readEvidenceId(raw) };
}

export async function cancelEvidenceUpload(
  evidenceId: string,
): Promise<CancelEvidenceUploadResponse> {
  const raw = await apiClient<CancelEvidenceUploadResponse & EvidenceIdWire>(
    `/api/citizen/evidences/${encodeURIComponent(evidenceId)}/cancel`,
    { method: 'POST' },
  );
  return { ...raw, evidenceId: readEvidenceId(raw) };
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

export type InitiateCitizenEvidenceUploadResponse = {
  uploadUrls: { evidenceId: string; uploadUrl: string }[];
};

export type CitizenEvidenceFileMetadata = {
  fileName: string;
  mimeType: string;
  fileSize: number;
};

export async function initiateCitizenEvidenceUpload(
  caseCode: string,
  files: CitizenEvidenceFileMetadata[],
): Promise<InitiateCitizenEvidenceUploadResponse> {
  const raw = await apiClient<{
    uploadUrls: { friendlyEvidenceId: string; uploadUrl: string }[];
  }>(`/api/citizen/evidences/by-case/${encodeURIComponent(caseCode)}/initiate`, {
    method: 'POST',
    body: { files },
  });
  return {
    uploadUrls: raw.uploadUrls.map((u) => ({
      evidenceId: readEvidenceId(u),
      uploadUrl: u.uploadUrl,
    })),
  };
}

export async function uploadCitizenEvidenceContent(
  uploadUrl: string,
  file: File,
  evidenceId: string,
  signal?: AbortSignal,
): Promise<ConfirmEvidenceUploadResponse> {
  return uploadEvidenceContent(uploadUrl, file, evidenceId, signal);
}

export type EvidenceAudience = 'citizen' | 'internal';

export function evidenceContentPath(
  evidenceId: string,
  audience: EvidenceAudience = 'citizen',
): string {
  const base =
    audience === 'internal' ? '/api/internal/evidences' : '/api/citizen/evidences';
  return `${base}/${encodeURIComponent(evidenceId)}/content`;
}

export async function fetchEvidenceBlob(
  evidenceId: string,
  options?: { signal?: AbortSignal; audience?: EvidenceAudience },
): Promise<Blob> {
  const response = await authorizedFetch(
    evidenceContentPath(evidenceId, options?.audience ?? 'citizen'),
    { signal: options?.signal },
  );
  if (!response.ok) {
    throw new EvidencePutError(response.status, `GET failed (${response.status})`);
  }
  return response.blob();
}
