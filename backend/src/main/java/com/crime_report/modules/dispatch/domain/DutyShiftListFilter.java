package com.crime_report.modules.dispatch.domain;

import java.time.Instant;
import java.util.UUID;

public record DutyShiftListFilter(
		UUID unitId,
		UUID userId,
		Instant from,
		Instant to,
		Boolean activeOnly,
		Instant at) {

	public DutyShiftListFilter {
		if (at == null) {
			at = Instant.now();
		}
	}
}
