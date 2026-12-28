package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.reportCase.lifecycle.PublicCaseStatus;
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
