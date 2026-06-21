package com.crime_report.modules.evidence.webModels;

import com.crime_report.modules.evidence.business.command.ConfirmEvidenceUploadResult;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;

import java.time.Instant;
import java.util.UUID;

public record ConfirmEvidenceUploadResponse(
		UUID evidenceId,
		EvidenceUploadStatus uploadStatus,
		Instant uploadedAt) {

	public static ConfirmEvidenceUploadResponse from(ConfirmEvidenceUploadResult result) {
		return new ConfirmEvidenceUploadResponse(
				result.evidenceId(),
				result.uploadStatus(),
				result.uploadedAt());
	}
}
