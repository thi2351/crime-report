package com.crime_report.modules.reportCase.lifecycle;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record InternalReportCaseSummaryResponse(
		UUID id,
		String caseCode,
		String status,
		String urgencyLevel,
		Integer urgencyScore,
		String urgencyStatus,
		String categoryCode,
		String categoryName,
		String descriptionSummary,
		String provinceCode,
		String wardCode,
		Instant reportedAt,
		Map<String, Boolean> urgencyAnswers,
		UUID handlingUnitId,
		UUID primaryOfficerId,
		String primaryOfficerUsername,
		String handlingUnitName) {
}
