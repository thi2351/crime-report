package com.crime_report.shared.exception;

public final class CaseLockErrors {

	public static final ErrorItem INVALID_LOCK_TOKEN =
			new ErrorItem("lockToken", "invalid", "Lock token is invalid or lock has expired.");

	public static final ErrorItem LOCK_NOT_OWNED =
			new ErrorItem("lockToken", "not_owned", "Lock is held by another officer.");

	public static final ErrorItem LOCK_NOT_FOUND =
			new ErrorItem("lock", "not_found", "No active lock for this case.");

	private CaseLockErrors() {
	}

}
