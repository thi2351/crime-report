package com.crime_report.modules.caselocking.webmodels;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CaseLockStatusResponse(
		UUID lockedByOfficerId,
		Instant lockedAt,
		Instant expiresAt,
		String lockToken) {

	public static CaseLockStatusResponse unlocked() {
		return new CaseLockStatusResponse(null, null, null, null);
	}
}
