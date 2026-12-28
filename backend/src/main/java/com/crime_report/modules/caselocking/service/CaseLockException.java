package com.crime_report.modules.caselocking.service;

import com.crime_report.shared.exception.CaseLockErrors;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ValidatorException;

public class CaseLockException extends RuntimeException {

	public enum Reason {
		NOT_FOUND,
		NOT_OWNED,
		INVALID_TOKEN
	}

	private final Reason reason;

	public CaseLockException(Reason reason) {
		super(reason.name());
		this.reason = reason;
	}

	public Reason reason() {
		return reason;
	}

	/** Mapping for the lock endpoints. {@link CaseMutationGuard} answers NOT_OWNED with 423 instead. */
	public ValidatorException toHttpError() {
		return switch (reason) {
			case NOT_FOUND -> Errors.badRequest(CaseLockErrors.LOCK_NOT_FOUND);
			case NOT_OWNED -> Errors.forbidden(CaseLockErrors.LOCK_NOT_OWNED);
			case INVALID_TOKEN -> Errors.badRequest(CaseLockErrors.INVALID_LOCK_TOKEN);
		};
	}
}
