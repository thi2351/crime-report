package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;

import java.time.Instant;

public record ConfirmEvidenceUploadResult(
		String friendlyEvidenceId,
		EvidenceUploadStatus uploadStatus,
		Instant uploadedAt) {
}
