package com.crime_report.modules.reportCase.closure;

import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import java.time.Instant;
import java.util.UUID;

public record CaseClosureResultRow(
		UUID id,
		UUID caseId,
		int closureSequence,
		InternalCaseStatus closureType,
		String descriptionText,
		InternalCaseStatus statusAtClose,
		String fileName,
		String mimeType,
		Long fileSize,
		String storageBucket,
		String storageKey,
		UUID publishedBy,
		Instant publishedAt,
		Instant supersededAt) {

	public boolean hasFile() {
		return storageKey != null && !storageKey.isBlank();
	}

	public boolean isActive() {
		return supersededAt == null;
	}
}
