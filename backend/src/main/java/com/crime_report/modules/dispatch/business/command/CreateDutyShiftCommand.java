package com.crime_report.modules.dispatch.business.command;

import java.time.Instant;
import java.util.UUID;

public record CreateDutyShiftCommand(
		UUID unitId,
		UUID userId,
		String roleOnDuty,
		Instant startsAt,
		Instant endsAt) {
}
