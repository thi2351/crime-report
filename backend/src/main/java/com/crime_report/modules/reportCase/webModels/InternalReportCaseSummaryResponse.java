package com.crime_report.modules.reportCase.webModels;

import java.time.Instant;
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
		boolean hasWeapon,
		boolean isHappeningNow,
		boolean hasInjuredPeople,
		UUID handlingUnitId,
		UUID primaryOfficerId,
		String primaryOfficerUsername,
		String handlingUnitName) {
}
