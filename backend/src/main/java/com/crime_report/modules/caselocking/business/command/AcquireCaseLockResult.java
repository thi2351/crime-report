package com.crime_report.modules.caselocking.business.command;

import java.time.Instant;
import java.util.UUID;

public record AcquireCaseLockResult(
		boolean acquired,
		String lockToken,
		UUID lockedByOfficerId,
		Instant expiresAt) {

	public AcquireCaseLockResult(boolean acquired, String lockToken, UUID lockedByOfficerId) {
		this(acquired, lockToken, lockedByOfficerId, null);
	}
}
