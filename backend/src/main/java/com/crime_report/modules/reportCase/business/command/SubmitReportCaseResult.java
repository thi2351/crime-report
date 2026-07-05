package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.reportCase.domain.PublicCaseStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.List;
import java.util.UUID;

public record SubmitReportCaseResult(
		@JsonIgnore UUID caseId,
		String caseCode,
		PublicCaseStatus publicStatus,
		String message,
		List<EvidenceUploadUrl> evidenceUploadUrls) {

	public record EvidenceUploadUrl(String friendlyEvidenceId, String uploadUrl) {
	}
}
