package com.crime_report.modules.dispatch.webModels;

import com.crime_report.modules.dispatch.domain.DutyShiftRow;

import java.time.Instant;
import java.util.UUID;

public record DutyShiftResponse(
		UUID id,
		UUID userId,
		String officerDisplayName,
		UUID unitId,
		String roleOnDuty,
		String provinceCode,
		String wardCode,
		Instant startsAt,
		Instant endsAt,
		boolean activeNow,
		int openCaseCount) {

	public static DutyShiftResponse from(DutyShiftRow row) {
		return new DutyShiftResponse(
				row.id(),
				row.userId(),
				row.officerDisplayName(),
				row.unitId(),
				row.roleOnDuty(),
				row.provinceCode(),
				row.wardCode(),
				row.startsAt(),
				row.endsAt(),
				row.activeNow(),
				row.openCaseCount());
	}
}
