package com.crime_report.modules.evidence.domain;

/** Values match {@code evidence_files.upload_status} in V1 migration. */
public enum EvidenceUploadStatus {
	PendingUpload,
	Uploaded,
	Expired,
	Deleted
}
