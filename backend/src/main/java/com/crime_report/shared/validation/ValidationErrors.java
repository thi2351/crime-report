package com.crime_report.shared.validation;

import java.util.ArrayList;
import java.util.List;

import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;

/**
 * Collects {@link ErrorItem}s and throws one {@link com.crime_report.shared.exception.ValidatorException}
 * with every issue — use for domain/business validation in handlers and {@code *Validator} services.
 * <p>
 * Request shape (null, blank, format) should use Jakarta {@code @Valid} on controller DTOs instead.
 */
public final class ValidationErrors {

	private final List<ErrorItem> items = new ArrayList<>();

	private ValidationErrors() {
	}

	public static ValidationErrors create() {
		return new ValidationErrors();
	}

	public ValidationErrors addIf(boolean condition, ErrorItem error) {
		if (condition) {
			items.add(error);
		}
		return this;
	}

	public ValidationErrors addIfNull(Object value, ErrorItem error) {
		return addIf(value == null, error);
	}

	public ValidationErrors addIfBlank(String value, ErrorItem error) {
		return addIf(value == null || value.isBlank(), error);
	}

	public boolean hasAny() {
		return !items.isEmpty();
	}

	public List<ErrorItem> toList() {
		return List.copyOf(items);
	}

	public void throwIfAny() {
		if (hasAny()) {
			throw Errors.badRequest(items);
		}
	}
}
