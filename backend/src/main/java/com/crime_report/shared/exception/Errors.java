package com.crime_report.shared.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.util.List;

/**
 * Factory for {@link ValidatorException} with HTTP status codes.
 * Domain error constants live in {@link AuthErrors}, {@link ReportCaseErrors},
 * {@link RoutingErrors}, {@link CrimeCategoryErrors}, {@link EvidenceErrors},
 * {@link DutyShiftErrors}, and {@link CaseLockErrors}.
 */
public final class Errors {

	private Errors() {
	}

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

	public static ValidatorException locked(ErrorItem error) {
		return of(HttpStatus.LOCKED, "Locked", error);
	}

	public static ValidatorException serviceUnavailable(ErrorItem error) {
		return of(HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", error);
	}

	public static ValidatorException userNotFound() {
		return coded(AuthErrors.USER_NOT_FOUND, HttpStatus.NOT_FOUND, AuthErrors.USER_NOT_FOUND_ITEM);
	}

	public static ValidatorException invalidToken() {
		return coded(AuthErrors.INVALID_TOKEN, HttpStatus.UNAUTHORIZED, AuthErrors.INVALID_REFRESH_TOKEN);
	}

	public static ValidatorException of(HttpStatusCode status, String title, ErrorItem error) {
		ValidatorException ex = new ValidatorException(title);
		ex.setHttpCode(status);
		ex.add(error);
		return ex;
	}

	static ValidatorException coded(String code, HttpStatusCode status, ErrorItem error) {
		ValidatorException ex = new ValidatorException(code);
		ex.setHttpCode(status);
		ex.add(error);
		return ex;
	}
}
