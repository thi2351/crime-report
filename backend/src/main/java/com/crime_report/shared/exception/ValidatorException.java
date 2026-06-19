package com.crime_report.shared.exception;

import org.springframework.http.HttpStatusCode;

import java.util.ArrayList;
import java.util.List;

public class ValidatorException extends RuntimeException {

	private HttpStatusCode httpCode;
	private final String title;
	private final List<ErrorItem> errors = new ArrayList<>();

	public ValidatorException(String title) {
		super(title);
		this.title = title;
	}

	public void add(String field, String code, String message) {
		errors.add(new ErrorItem(field, code, message));
	}

	public void add(ErrorItem error) {
		errors.add(error);
	}

	public boolean hasAny() {
		return !errors.isEmpty();
	}

	public HttpStatusCode getHttpCode() {
		return httpCode;
	}

	public void setHttpCode(HttpStatusCode httpCode) {
		this.httpCode = httpCode;
	}

	public List<ErrorItem> getErrors() {
		return errors;
	}

	public String getTitle() {
		return title;
	}
}
