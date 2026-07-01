package com.crime_report.shared.exception;

public final class DutyShiftErrors {

	public static final ErrorItem DUTY_SHIFT_NOT_FOUND =
			new ErrorItem("dutyShift", "not_found", "Duty shift not found.");

	public static final ErrorItem DUTY_SHIFT_OVERLAP =
			new ErrorItem("dutyShift", "overlap", "Officer already has an overlapping duty shift.");

	public static final ErrorItem DUTY_SHIFT_OFFICER_NOT_IN_UNIT =
			new ErrorItem("userId", "not_in_unit", "Officer is not assigned to the target unit.");

	public static final ErrorItem DUTY_SHIFT_REFERENCED_BY_AUDIT =
			new ErrorItem("dutyShift", "referenced_by_audit",
					"Cannot delete duty shift referenced by dispatch audit history.");

	public static final ErrorItem DUTY_SHIFT_INVALID_TIME_RANGE =
			new ErrorItem("dutyShift", "invalid_time_range", "Shift end time must be after start time.");

	public static final ErrorItem DUTY_SHIFT_INVALID_ROLE =
			new ErrorItem("roleOnDuty", "invalid", "Role on duty must be DUTY_OFFICER or INVESTIGATOR.");

	public static final ErrorItem DUTY_SHIFT_FILTER_REQUIRED =
			new ErrorItem("dutyShift", "filter_required", "Either unitId or userId query parameter is required.");

	private DutyShiftErrors() {
	}
}
