package com.crime_report.modules.reportCase.webModels;

import com.crime_report.modules.reportCase.domain.PublicCaseStatus;

import java.time.Instant;

public record CitizenReportCaseSummaryResponse(
		String caseCode,
		PublicCaseStatus publicStatus,
		String message,
		Instant reportedAt,
		String categoryCode,
		String categoryName,
		String descriptionSummary,
		EvidenceSummaryResponse evidenceSummary) {
}
