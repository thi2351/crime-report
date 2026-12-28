package com.crime_report.modules.reportCase.closure;

import java.time.Instant;
import java.util.UUID;

public record ClosureAttachmentRow(
		UUID id,
		UUID caseId,
		UUID uploadedBy,
		String fileName,
		String mimeType,
		long fileSize,
		String storageBucket,
		String storageKey,
		ClosureAttachmentUploadStatus uploadStatus,
		Instant uploadExpiresAt,
		Instant createdAt,
		Instant updatedAt) {
}
