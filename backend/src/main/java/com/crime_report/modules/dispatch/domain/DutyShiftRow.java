package com.crime_report.modules.dispatch.domain;

import java.time.Instant;
import java.util.UUID;

public record DutyShiftRow(
		UUID id,
		UUID userId,
		String officerDisplayName,
		UUID unitId,
		String roleOnDuty,
		String provinceCode,
		String wardCode,
		Instant startsAt,
		Instant endsAt,
		int openCaseCount,
		boolean activeNow) {
}
