package com.crime_report.shared.exception;

public final class ReportCaseErrors {

	public static final ErrorItem REPORT_CASE_NOT_FOUND =
			new ErrorItem("reportCase", "not_found", "Report case not found.");

	public static final ErrorItem REPORT_CASE_VERSION_CONFLICT =
			new ErrorItem("reportCase", "version_conflict", "Report case was updated by another user or does not exist.");

	public static final ErrorItem UNKNOWN_CRIME_CATEGORY =
			new ErrorItem("categoryCode", "unknown", "Unknown crime category.");

	public static final ErrorItem PROVINCE_CODE_REQUIRED =
			new ErrorItem("provinceCode", "required", "Province code is required.");

	public static final ErrorItem WARD_CODE_REQUIRED =
			new ErrorItem("wardCode", "required", "Ward code is required.");

	public static final ErrorItem UNKNOWN_PROVINCE_CODE =
			new ErrorItem("provinceCode", "unknown", "Unknown province code.");

	public static final ErrorItem UNKNOWN_WARD_CODE =
			new ErrorItem("wardCode", "unknown", "Unknown ward code or ward does not belong to province.");

	public static final ErrorItem CITIZEN_PROFILE_INCOMPLETE =
			new ErrorItem("profile", "incomplete", "Citizen profile is missing required contact information.");

	public static final ErrorItem JURISDICTION_DENIED =
			new ErrorItem("reportCase", "forbidden", "Case is outside your jurisdiction.");

	public static final ErrorItem REPORTER_IDENTITY_NOT_FOUND =
			new ErrorItem("reporterIdentity", "not_found", "Reporter identity not found for this case.");

	public static final ErrorItem INVALID_INTERNAL_STATUS =
			new ErrorItem("status", "invalid", "Invalid internal case status.");

	public static final ErrorItem INVALID_STATUS_TRANSITION =
			new ErrorItem("status", "invalid_transition", "Invalid case status transition.");

	public static final ErrorItem ASSIGNED_UNIT_REQUIRED =
			new ErrorItem("handlingUnitId", "required", "Investigation unit is required for transfer.");

	public static final ErrorItem NO_ON_DUTY_INVESTIGATOR_AT_UNIT =
			new ErrorItem("handlingUnitId", "no_on_duty_investigator",
					"No on-duty investigator is available at the selected unit.");

	public static final ErrorItem INVESTIGATION_TARGET_NOT_ALLOWED =
			new ErrorItem("handlingUnitId", "not_allowed",
					"The selected unit is not a valid investigation target for this case category.");

	public static final ErrorItem POLICE_UNIT_NOT_FOUND =
			new ErrorItem("handlingUnitId", "not_found", "Police unit not found or inactive.");

	public static final ErrorItem TRANSFER_NOT_ASSIGNED_OFFICER =
			new ErrorItem("reportCase", "forbidden", "Only the assigned officer may transfer this case.");

	public static final ErrorItem NOT_ON_CASE_STAFF =
			new ErrorItem("reportCase", "forbidden", "You are not assigned to this case.");

	public static final ErrorItem STAFF_MANAGEMENT_REQUIRES_COMMANDER =
			new ErrorItem("reportCase", "forbidden", "Only a commander may manage case staff.");

	public static final ErrorItem STAFF_ALREADY_ASSIGNED =
			new ErrorItem("userId", "already_assigned", "User is already on the case team.");

	public static final ErrorItem CANNOT_REMOVE_PRIMARY =
			new ErrorItem("userId", "invalid", "Primary assignee cannot be removed via staff API.");

	public static final ErrorItem CANNOT_ADD_PRIMARY_VIA_STAFF =
			new ErrorItem("assignmentRole", "invalid", "Primary assignee must be set via claim or assignment API.");

	public static final ErrorItem STAFF_USER_NOT_FOUND =
			new ErrorItem("userId", "not_found", "Staff user not found or inactive.");

	public static final ErrorItem STAFF_USER_NOT_INTERNAL =
			new ErrorItem("userId", "invalid", "Staff user must be an internal account.");

	public static final ErrorItem INVALID_URGENCY_LEVEL =
			new ErrorItem("urgencyLevel", "invalid", "Invalid urgency level.");

	public static final ErrorItem INVALID_SORT_DIRECTION =
			new ErrorItem("sortDirection", "invalid", "Sort direction must be asc or desc.");

	public static final ErrorItem INVALID_REPORTED_RANGE =
			new ErrorItem("reportedTo", "invalid", "reportedFrom must be before or equal to reportedTo.");

	public static final ErrorItem INVALID_QUEUE_PHASE =
			new ErrorItem("queuePhase", "invalid", "queuePhase must be VERIFICATION or INVESTIGATION.");

	public static final ErrorItem UNIT_QUEUE_REQUIRES_EXCLUSIVE_FILTERS =
			new ErrorItem("unitQueue", "invalid", "unitQueue cannot be combined with assignedToMe.");

	public static final ErrorItem QUEUE_PHASE_REQUIRES_UNIT_QUEUE =
			new ErrorItem("queuePhase", "invalid", "queuePhase requires unitQueue=true.");

	public static final ErrorItem UNIT_QUEUE_UNIT_NOT_RESOLVED =
			new ErrorItem("unitQueue", "forbidden", "No eligible unit for unit queue filter.");

	private ReportCaseErrors() {
	}
}
