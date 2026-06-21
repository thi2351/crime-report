package com.crime_report.modules.evidence.webModels;

import com.crime_report.modules.evidence.business.command.CancelEvidenceUploadResult;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;

import java.util.UUID;

public record CancelEvidenceUploadResponse(UUID evidenceId, EvidenceUploadStatus uploadStatus) {

	public static CancelEvidenceUploadResponse from(CancelEvidenceUploadResult result) {
		return new CancelEvidenceUploadResponse(result.evidenceId(), result.uploadStatus());
	}
}
