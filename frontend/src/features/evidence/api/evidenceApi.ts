/** MinIO direct upload + confirm-upload */

export const evidenceApi = {
  confirmUpload: (evidenceId: string) => `/api/evidences/${evidenceId}/confirm-upload`,
};
