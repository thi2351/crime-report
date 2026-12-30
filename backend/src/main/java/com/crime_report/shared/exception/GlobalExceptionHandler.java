package com.crime_report.shared.exception;

import com.crime_report.modules.reportCase.reporter.DecryptPermissionDenialAuditor;
import com.crime_report.shared.exception.AuthErrors;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice(basePackages = "com.crime_report")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private final DecryptPermissionDenialAuditor decryptPermissionDenialAuditor;

	public GlobalExceptionHandler(DecryptPermissionDenialAuditor decryptPermissionDenialAuditor) {
		this.decryptPermissionDenialAuditor = decryptPermissionDenialAuditor;
	}

	@ExceptionHandler(ValidatorException.class)
	public ResponseEntity<ProblemDetail> onValidate(ValidatorException ex) {
		HttpStatusCode status;
		if (AuthErrors.USER_NOT_FOUND.equals(ex.getMessage())) {
			status = HttpStatus.NOT_FOUND;
		} else if (AuthErrors.INVALID_TOKEN.equals(ex.getMessage())) {
			status = HttpStatus.UNAUTHORIZED;
		} else {
			status = ex.getHttpCode() != null ? ex.getHttpCode() : HttpStatus.BAD_REQUEST;
		}

		ProblemDetail problem = ProblemDetail.forStatus(status);
		if (ex.getTitle() != null) {
			problem.setTitle(ex.getTitle());
		}
		if (ex.hasAny()) {
			problem.setDetail(ex.getErrors().get(0).message());
		}
		problem.setProperty("errors", ex.getErrors());
		return ResponseEntity.status(status).body(problem);
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ProblemDetail> onBeanValidation(MethodArgumentNotValidException ex) {
		ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
		problem.setTitle("Bad Request");
		problem.setDetail("Validation failed");
		problem.setProperty("errors", collectFieldErrors(
				ex.getBindingResult().getFieldErrors(),
				ex.getBindingResult().getGlobalErrors()));
		return ResponseEntity.badRequest().body(problem);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ProblemDetail> onConstraintViolation(ConstraintViolationException ex) {
		ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
		problem.setTitle("Bad Request");
		problem.setDetail("Validation failed");
		var items = ex.getConstraintViolations().stream()
				.map(violation -> Map.of(
						"field", violation.getPropertyPath().toString(),
						"code", violation.getMessageTemplate(),
						"message", violation.getMessage()))
				.toList();
		problem.setProperty("errors", items);
		return ResponseEntity.badRequest().body(problem);
	}

	@ExceptionHandler(BindException.class)
	public ResponseEntity<ProblemDetail> onBindException(BindException ex) {
		ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
		problem.setTitle("Bad Request");
		problem.setDetail("Validation failed");
		problem.setProperty("errors", collectFieldErrors(
				ex.getBindingResult().getFieldErrors(),
				ex.getBindingResult().getGlobalErrors()));
		return ResponseEntity.badRequest().body(problem);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ProblemDetail> onNotReadable(HttpMessageNotReadableException ex) {
		ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
		problem.setTitle("Bad Request");
		problem.setDetail("Request body is not readable");
		problem.setProperty("errors", List.of(Map.of(
				"field", "body",
				"code", "malformed_json",
				"message", "Request body is not readable JSON.")));
		return ResponseEntity.badRequest().body(problem);
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<ProblemDetail> onDataIntegrity(DataIntegrityViolationException ex) {
		ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.CONFLICT);
		problem.setTitle("Conflict");
		problem.setDetail("Duplicate value violates a unique constraint");
		problem.setProperty("errors", List.of(Map.of(
				"field", "global",
				"code", "unique_violation",
				"message", "Duplicate value violates a unique constraint.")));
		return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<ProblemDetail> onAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
		decryptPermissionDenialAuditor.auditIfDecryptDenied(request);
		ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.FORBIDDEN);
		problem.setTitle("Forbidden");
		String message = ex.getMessage() != null ? ex.getMessage() : "Access denied";
		problem.setDetail(message);
		problem.setProperty("errors", List.of(Map.of(
				"field", "global",
				"code", "access_denied",
				"message", message)));
		return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
	}

	/**
	 * The client (SSE subscriber, usually) disconnected mid-response — e.g. tab closed, network
	 * drop. Writing a JSON ProblemDetail here would itself fail (the response's Content-Type is
	 * already locked to text/event-stream), producing a second, noisier stack trace for the same
	 * non-event. Nothing to send to a party that's already gone; just record it quietly.
	 */
	@ExceptionHandler(AsyncRequestNotUsableException.class)
	public void onAsyncRequestNotUsable(AsyncRequestNotUsableException ex) {
		log.debug("Async request no longer usable (client disconnected)", ex);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ProblemDetail> onAny(Exception ex) {
		log.error("Unhandled exception", ex);
		ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR);
		problem.setTitle("Internal Server Error");
		problem.setDetail("An unexpected error occurred");
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
	}

	private static List<Map<String, String>> collectFieldErrors(
			List<FieldError> fieldErrors,
			List<ObjectError> globalErrors) {
		List<Map<String, String>> items = new ArrayList<>();
		for (FieldError fieldError : fieldErrors) {
			items.add(Map.of(
					"field", fieldError.getField(),
					"code", fieldError.getCode() != null ? fieldError.getCode() : "invalid",
					"message", fieldError.getDefaultMessage() != null ? fieldError.getDefaultMessage() : "Invalid value"));
		}
		for (ObjectError globalError : globalErrors) {
			items.add(Map.of(
					"field", "global",
					"code", globalError.getCode() != null ? globalError.getCode() : "invalid",
					"message", globalError.getDefaultMessage() != null ? globalError.getDefaultMessage() : "Invalid value"));
		}
		return items;
	}
}
