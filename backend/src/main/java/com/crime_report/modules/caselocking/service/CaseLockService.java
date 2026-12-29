package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import com.crime_report.modules.caselocking.domain.CaseLockStatus;

import java.util.Optional;
import java.util.UUID;

public interface CaseLockService {

	AcquireCaseLockResult tryAcquire(UUID caseId, UUID officerId);

	void heartbeat(UUID caseId, UUID officerId, String lockToken);

	void release(UUID caseId, UUID officerId, String lockToken);

	Optional<CaseLockStatus> getStatus(UUID caseId);

	/**
	 * When no lock exists, succeeds. When lock is held by {@code officerId}, requires a non-blank
	 * {@code lockToken} that matches the stored token. Otherwise throws {@link CaseLockException}
	 * with {@code NOT_OWNED} or {@code INVALID_TOKEN}.
	 */
	void validateOwnerLock(UUID caseId, UUID officerId, String lockToken);
}
