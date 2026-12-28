package com.crime_report.modules.reportCase.lifecycle;

import java.time.Instant;
import java.util.UUID;

public record ReportCaseRow(
		UUID id,
		String caseCode,
		UUID categoryId,
		String description,
		Instant occurredAt,
		Instant reportedAt,
		String status,
		boolean hasWeapon,
		boolean isHappeningNow,
		boolean hasInjuredPeople,
		Integer urgencyScore,
		String urgencyLevel,
		String urgencyStatus,
		String urgencyAnswersJson,
		String provinceCode,
		String wardCode,
		String addressText,
		UUID handlingUnitId,
		UUID primaryOfficerId,
		UUID receivingUnitId,
		int version,
		Instant createdAt) {

	public InternalCaseStatus internalStatus() {
		return InternalCaseStatus.valueOf(status);
	}
}
