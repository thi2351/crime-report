package com.crime_report.shared.exception;

public final class ReportCaseErrors {

	public static final ErrorItem REPORT_CASE_NOT_FOUND =
			new ErrorItem("reportCase", "not_found", "Report case not found.");

	public static final ErrorItem REPORT_CASE_VERSION_CONFLICT =
			new ErrorItem("reportCase", "version_conflict", "Report case was updated by another user or does not exist.");

	public static final ErrorItem ASSIGN_INTENT_CONFLICT =
			new ErrorItem("reportCase", "assign_intent_conflict",
					"Another commander is assigning this case. Please wait and try again.");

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

	public static final ErrorItem INVESTIGATION_HANDOFF_REQUIRES_ACCEPT =
			new ErrorItem("toStatus", "requires_accept",
					"Investigation handoff must be initiated via investigation-handoff-requests and accepted by the target unit.");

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

	public static final ErrorItem INVALID_URGENCY_THRESHOLDS =
			new ErrorItem("thresholds", "invalid", "Urgency thresholds must satisfy CRITICAL > HIGH > MEDIUM.");

	public static final ErrorItem INVALID_BASE_URGENCY_SCORE =
			new ErrorItem("baseUrgencyScore", "invalid", "Base urgency score must be between 0 and 100.");

	public static final ErrorItem URGENCY_CRITERION_DUPLICATE_CODE =
			new ErrorItem("code", "duplicate", "Urgency criterion code already exists.");

	public static final ErrorItem URGENCY_CRITERION_NOT_FOUND =
			new ErrorItem("code", "not_found", "Urgency criterion not found.");

	public static final ErrorItem UNKNOWN_URGENCY_CRITERION =
			new ErrorItem("enabledCriterionCodes", "unknown", "Unknown urgency criterion code.");

	public static final ErrorItem INACTIVE_URGENCY_CRITERION =
			new ErrorItem("enabledCriterionCodes", "inactive", "Cannot enable an inactive urgency criterion.");

	public static final ErrorItem URGENCY_ANSWER_NOT_ENABLED =
			new ErrorItem("urgencyAnswers", "not_enabled", "Urgency answer provided for a criterion not enabled for this category.");

	public static final ErrorItem INVALID_URGENCY_CRITERION_WEIGHT =
			new ErrorItem("weight", "invalid", "Criterion weight must be between 0 and 100.");

	public static final ErrorItem INVALID_SORT_DIRECTION =
			new ErrorItem("sortDirection", "invalid", "Sort direction must be asc or desc.");

	public static final ErrorItem INVALID_SORT_KEY =
			new ErrorItem("sortKey", "invalid", "Unsupported sort key.");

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

	public static final ErrorItem CASE_NOTE_NOT_FOUND =
			new ErrorItem("noteId", "not_found", "Case note not found.");

	public static final ErrorItem CASE_CLOSED_FOR_NOTES =
			new ErrorItem("reportCase", "closed", "Case is closed; notes cannot be created or updated.");

	public static final ErrorItem CASE_NOTE_BODY_EMPTY =
			new ErrorItem("bodyHtml", "required", "Note body must not be empty.");

	public static final ErrorItem CLOSURE_RESULT_NOT_FOUND =
			new ErrorItem("closure", "not_found", "Closure result not found.");

	public static final ErrorItem CLOSURE_ATTACHMENT_NOT_FOUND =
			new ErrorItem("closureAttachment", "not_found", "Closure attachment not found.");

	public static final ErrorItem CASE_ALREADY_CLOSED =
			new ErrorItem("reportCase", "closed", "Case is already closed.");

	public static final ErrorItem CASE_NOT_CLOSED =
			new ErrorItem("reportCase", "not_closed", "Case is not closed.");

	public static final ErrorItem CLOSURE_RESULT_REQUIRED =
			new ErrorItem("closure", "required", "A closure result description or file is required.");

	public static final ErrorItem CLOSE_REQUIRES_CLOSE_ENDPOINT =
			new ErrorItem("toStatus", "requires_close",
					"Closing a case requires POST /close with a closure result.");

	public static final ErrorItem CLOSURE_IMMUTABLE =
			new ErrorItem("closure", "immutable", "Published closure results cannot be modified.");

	public static final ErrorItem MARK_SPAM_NOT_ALLOWED =
			new ErrorItem("toStatus", "forbidden", "Cannot mark case as spam.");

	public static final ErrorItem MARK_SPAM_WHILE_ROUTING_PENDING =
			new ErrorItem("toStatus", "routing_pending", "Cannot mark case as spam while a transfer is pending.");

	public static final ErrorItem ANONYMITY_ACKNOWLEDGMENT_REQUIRED =
			new ErrorItem("anonymityAcknowledged", "required",
					"Anonymity acknowledgment is required before submitting a report.");

	private ReportCaseErrors() {
	}
}
