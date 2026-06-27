package com.crime_report.modules.evidence.webModels;

import com.crime_report.modules.evidence.business.command.CancelEvidenceUploadResult;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;

public record CancelEvidenceUploadResponse(String friendlyEvidenceId, EvidenceUploadStatus uploadStatus) {

	public static CancelEvidenceUploadResponse from(CancelEvidenceUploadResult result) {
		return new CancelEvidenceUploadResponse(result.friendlyEvidenceId(), result.uploadStatus());
	}
}
