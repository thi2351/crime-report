package com.crime_report.modules.dispatch.webModels;

import com.crime_report.modules.dispatch.domain.ActiveDutyShift;

import java.time.Instant;
import java.util.UUID;

public record DutyShiftMeResponse(
		boolean onDuty,
		UUID unitId,
		String unitName,
		String wardCode,
		Instant shiftEndsAt) {

	public static DutyShiftMeResponse offDuty() {
		return new DutyShiftMeResponse(false, null, null, null, null);
	}

	public static DutyShiftMeResponse from(ActiveDutyShift shift) {
		return new DutyShiftMeResponse(true, shift.unitId(), shift.unitName(), shift.wardCode(), shift.endsAt());
	}
}
