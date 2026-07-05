package com.crime_report.modules.dispatch.business.query;

import java.time.Instant;
import java.util.UUID;

public record ListDutyShiftsQuery(
		UUID unitId,
		UUID userId,
		Instant from,
		Instant to,
		Boolean activeOnly,
		Instant at) {
}
