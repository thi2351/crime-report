package com.crime_report.shared.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.util.List;

public final class Errors {

	private Errors() {
	}

	public static final String USER_NOT_FOUND = "USER_NOT_FOUND";
	public static final String INVALID_TOKEN = "INVALID_TOKEN";

	// Auth
	public static final ErrorItem USERNAME_EXISTS =
			new ErrorItem("username", "existed", "Username already taken.");

	public static final ErrorItem EMAIL_EXISTS =
			new ErrorItem("email", "existed", "Email already registered.");

	public static final ErrorItem INVALID_CREDENTIALS =
			new ErrorItem("credentials", "invalid", "Invalid username or password.");

	public static final ErrorItem ACCOUNT_DISABLED =
			new ErrorItem("account", "disabled", "Account is disabled.");

	public static final ErrorItem AUTHENTICATION_REQUIRED =
			new ErrorItem("global", "unauthorized", "Authentication required.");

	public static final ErrorItem INVALID_REFRESH_TOKEN =
			new ErrorItem("refreshToken", "invalid", "Invalid or expired refresh token.");

	public static final ErrorItem REFRESH_TOKEN_USER_MISMATCH =
			new ErrorItem("refreshToken", "invalid", "Refresh token does not match user.");

	public static final ErrorItem USER_NOT_FOUND_ITEM =
			new ErrorItem("user", "not_found", "User not found.");

	// Report case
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

	public static final ErrorItem INVALID_URGENCY_LEVEL =
			new ErrorItem("urgencyLevel", "invalid", "Invalid urgency level.");

	public static final ErrorItem INVALID_SORT_DIRECTION =
			new ErrorItem("sortDirection", "invalid", "Sort direction must be asc or desc.");

	public static final ErrorItem INVALID_REPORTED_RANGE =
			new ErrorItem("reportedTo", "invalid", "reportedFrom must be before or equal to reportedTo.");

	// Crime category admin
	public static final ErrorItem CRIME_CATEGORY_DUPLICATE_CODE =
			new ErrorItem("code", "duplicate", "A category with this code already exists.");

	public static final ErrorItem CRIME_CATEGORY_NOT_FOUND =
			new ErrorItem("categoryId", "not_found", "Crime category not found.");

	// Evidence
	public static final ErrorItem EVIDENCE_NOT_FOUND =
			new ErrorItem("evidence", "not_found", "Evidence not found.");

	public static final ErrorItem EVIDENCE_METADATA_UNAVAILABLE =
			new ErrorItem("evidence", "unavailable", "Evidence metadata could not be loaded.");

	public static final ErrorItem CASE_CLOSED_FOR_EVIDENCE =
			new ErrorItem("reportCase", "closed", "Case is closed; evidence upload is not allowed.");

	public static final ErrorItem EVIDENCE_UPLOAD_NOT_ALLOWED =
			new ErrorItem("evidence", "forbidden", "You are not allowed to upload evidence for this case.");

	public static final ErrorItem EVIDENCE_UPLOAD_USER_MISMATCH =
			new ErrorItem("evidence", "forbidden", "Only the user who initiated the upload may upload this file.");

	public static final ErrorItem EVIDENCE_TOO_MANY_FILES =
			new ErrorItem("evidenceFiles", "too_many", "Too many evidence files in one request.");

	public static final ErrorItem EVIDENCE_FILE_TOO_LARGE =
			new ErrorItem("fileSize", "too_large", "Evidence file exceeds the maximum allowed size.");

	public static final ErrorItem EVIDENCE_MIME_NOT_ALLOWED =
			new ErrorItem("mimeType", "not_allowed", "Evidence MIME type is not allowed.");

	public static final ErrorItem EVIDENCE_OBJECT_NOT_FOUND =
			new ErrorItem("evidence", "object_missing", "Evidence file was not found in storage.");

	public static final ErrorItem EVIDENCE_SIZE_MISMATCH =
			new ErrorItem("evidence", "size_mismatch", "Uploaded file size does not match declared size.");

	public static final ErrorItem EVIDENCE_MIME_MISMATCH =
			new ErrorItem("evidence", "mime_mismatch", "Uploaded file content type does not match declared type.");

	public static ValidatorException badRequest(ErrorItem error) {
		return of(HttpStatus.BAD_REQUEST, "Bad Request", error);
	}

	public static ValidatorException badRequest(List<ErrorItem> errors) {
		ValidatorException ex = new ValidatorException("Bad Request");
		ex.setHttpCode(HttpStatus.BAD_REQUEST);
		for (ErrorItem error : errors) {
			ex.add(error);
		}
		return ex;
	}

	public static ValidatorException unauthorized(ErrorItem error) {
		return of(HttpStatus.UNAUTHORIZED, "Unauthorized", error);
	}

	public static ValidatorException forbidden(ErrorItem error) {
		return of(HttpStatus.FORBIDDEN, "Forbidden", error);
	}

	public static ValidatorException notFound(ErrorItem error) {
		return of(HttpStatus.NOT_FOUND, "Not Found", error);
	}

	public static ValidatorException conflict(ErrorItem error) {
		return of(HttpStatus.CONFLICT, "Conflict", error);
	}

	public static ValidatorException serviceUnavailable(ErrorItem error) {
		return of(HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", error);
	}

	public static ValidatorException userNotFound() {
		return coded(Errors.USER_NOT_FOUND, HttpStatus.NOT_FOUND, USER_NOT_FOUND_ITEM);
	}

	public static ValidatorException invalidToken() {
		return coded(Errors.INVALID_TOKEN, HttpStatus.UNAUTHORIZED, INVALID_REFRESH_TOKEN);
	}

	public static ValidatorException of(HttpStatusCode status, String title, ErrorItem error) {
		ValidatorException ex = new ValidatorException(title);
		ex.setHttpCode(status);
		ex.add(error);
		return ex;
	}

	private static ValidatorException coded(String code, HttpStatusCode status, ErrorItem error) {
		ValidatorException ex = new ValidatorException(code);
		ex.setHttpCode(status);
		ex.add(error);
		return ex;
	}
}
