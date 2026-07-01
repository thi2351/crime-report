package com.crime_report.modules.dispatch.webModels;

import com.crime_report.modules.dispatch.domain.DutyShiftRow;

import java.time.Instant;
import java.util.UUID;

public record DispatchMatrixOfficerResponse(
		UUID userId,
		String displayName,
		String roleOnDuty,
		UUID shiftId,
		Instant startsAt,
		Instant endsAt,
		int openCaseCount,
		boolean activeNow) {

	public static DispatchMatrixOfficerResponse from(DutyShiftRow row) {
		return new DispatchMatrixOfficerResponse(
				row.userId(),
				row.officerDisplayName(),
				row.roleOnDuty(),
				row.id(),
				row.startsAt(),
				row.endsAt(),
				row.openCaseCount(),
				row.activeNow());
	}
}
