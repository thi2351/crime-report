package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.docEntities.ReporterIdentityAccessLogEntity;
import com.crime_report.modules.reportCase.docEntities.repository.ReporterIdentityAccessLogJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Persists reporter-identity decrypt audit rows (FR-19, NFR-2).
 *
 * <p>{@code REQUIRES_NEW} is intentional and load-bearing: the DENIED path writes an audit row and
 * then rethrows the authorization exception, which rolls back the caller's transaction. A separate
 * transaction guarantees the audit row survives that rollback — otherwise the failed-access record
 * would be silently lost.
 */
@Service
public class ReporterIdentityAccessLogWriter {

	public static final String OUTCOME_SUCCESS = "SUCCESS";
	public static final String OUTCOME_DENIED = "DENIED";

	private final ReporterIdentityAccessLogJpaRepository repository;

	public ReporterIdentityAccessLogWriter(ReporterIdentityAccessLogJpaRepository repository) {
		this.repository = repository;
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void write(UUID caseId, UUID reporterIdentityId, UUID actorUserId,
			String outcome, String reason, String clientIp) {
		var entity = new ReporterIdentityAccessLogEntity();
		entity.setId(UUID.randomUUID());
		entity.setCaseId(caseId);
		entity.setReporterIdentityId(reporterIdentityId);
		entity.setActorUserId(actorUserId);
		entity.setOutcome(outcome);
		entity.setReason(reason);
		entity.setClientIp(clientIp);
		entity.setCreatedAt(Instant.now());
		repository.save(entity);
	}
}
