package com.crime_report.modules.evidence.webmodels;

import com.crime_report.modules.evidence.business.command.ConfirmEvidenceUploadResult;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;

import java.time.Instant;

public record ConfirmEvidenceUploadResponse(
		String friendlyEvidenceId,
		EvidenceUploadStatus uploadStatus,
		Instant uploadedAt) {

	public static ConfirmEvidenceUploadResponse from(ConfirmEvidenceUploadResult result) {
		return new ConfirmEvidenceUploadResponse(
				result.friendlyEvidenceId(),
				result.uploadStatus(),
				result.uploadedAt());
	}
}
