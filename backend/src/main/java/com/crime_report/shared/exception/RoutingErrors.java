package com.crime_report.shared.exception;

public final class RoutingErrors {

	public static final ErrorItem ROUTING_REQUEST_PENDING =
			new ErrorItem("routingRequest", "pending", "A routing request is already pending for this case.");

	public static final ErrorItem ROUTING_REQUEST_NOT_FOUND =
			new ErrorItem("routingRequest", "not_found", "Routing request not found.");

	public static final ErrorItem ROUTING_REQUEST_NOT_PENDING =
			new ErrorItem("routingRequest", "not_pending", "Routing request is not pending.");

	public static final ErrorItem INVALID_ROUTING_TARGET =
			new ErrorItem("targetUnitId", "invalid", "Invalid routing target unit.");

	public static final ErrorItem ROUTING_TARGET_UNIT_REQUIRED =
			new ErrorItem("targetUnitId", "required", "Target unit is required for unit transfer.");

	public static final ErrorItem ROUTING_SOURCE_UNIT_REQUIRED =
			new ErrorItem("reportCase", "invalid", "Case must have an assigned unit before routing.");

	public static final ErrorItem ROUTING_NOT_TARGET_UNIT =
			new ErrorItem("routingRequest", "forbidden", "You are not in the target unit for this routing request.");

	public static final ErrorItem ROUTING_INVALID_STATUS =
			new ErrorItem("reportCase", "invalid_status",
					"Routing is not allowed for the current case status.");

	public static final ErrorItem ROUTING_REQUEST_STATUS_INVALID =
			new ErrorItem("status", "invalid", "Invalid routing request status filter.");

	public static final ErrorItem ROUTING_TYPE_REQUIRED =
			new ErrorItem("routingType", "required", "Routing type is required.");

	public static final ErrorItem ROUTING_REASON_REQUIRED =
			new ErrorItem("reason", "required", "Routing reason is required.");

	public static final ErrorItem CASE_ALREADY_CLAIMED =
			new ErrorItem("reportCase", "already_claimed", "This case has already been claimed.");

	public static final ErrorItem OFF_DUTY_CANNOT_CLAIM =
			new ErrorItem("reportCase", "forbidden", "You must be on duty at the handling unit to claim this case.");

	public static final ErrorItem CLAIM_NOT_IN_HANDLING_UNIT =
			new ErrorItem("reportCase", "forbidden", "Case is not in your unit queue.");

	public static final ErrorItem CLAIM_WRONG_PHASE =
			new ErrorItem("reportCase", "invalid_status", "Case is not available for verification claim.");

	private RoutingErrors() {
	}
}
