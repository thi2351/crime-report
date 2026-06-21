package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;

import java.time.Instant;
import java.util.UUID;

public record ConfirmEvidenceUploadResult(
		UUID evidenceId,
		EvidenceUploadStatus uploadStatus,
		Instant uploadedAt) {
}
