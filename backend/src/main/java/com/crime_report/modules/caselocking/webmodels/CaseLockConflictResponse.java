package com.crime_report.modules.caselocking.webmodels;

import java.time.Instant;
import java.util.UUID;

public record CaseLockConflictResponse(
		boolean acquired,
		UUID lockedByOfficerId,
		String lockedByOfficerName,
		Instant expiresAt) {
}
