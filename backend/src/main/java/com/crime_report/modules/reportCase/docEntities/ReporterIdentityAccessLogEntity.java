package com.crime_report.modules.reportCase.docEntities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Audit record for every reporter-identity decrypt attempt (FR-19, NFR-2). Written on both
 * successful decrypt and authorization failure. Columns are plain values (no JPA relationships) —
 * the DB-level FKs live in the Flyway migration only, mirroring {@link CategoryChangeAuditEntity}.
 */
@Entity
@Table(name = "reporter_identity_access_log")
public class ReporterIdentityAccessLogEntity {

	@Id
	private UUID id;

	@Column(name = "case_id", nullable = false)
	private UUID caseId;

	@Column(name = "reporter_identity_id")
	private UUID reporterIdentityId;

	@Column(name = "actor_user_id", nullable = false)
	private UUID actorUserId;

	@Column(name = "outcome", nullable = false)
	private String outcome;

	@Column(name = "reason")
	private String reason;

	@Column(name = "client_ip")
	private String clientIp;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public UUID getCaseId() {
		return caseId;
	}

	public void setCaseId(UUID caseId) {
		this.caseId = caseId;
	}

	public UUID getReporterIdentityId() {
		return reporterIdentityId;
	}

	public void setReporterIdentityId(UUID reporterIdentityId) {
		this.reporterIdentityId = reporterIdentityId;
	}

	public UUID getActorUserId() {
		return actorUserId;
	}

	public void setActorUserId(UUID actorUserId) {
		this.actorUserId = actorUserId;
	}

	public String getOutcome() {
		return outcome;
	}

	public void setOutcome(String outcome) {
		this.outcome = outcome;
	}

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
	}

	public String getClientIp() {
		return clientIp;
	}

	public void setClientIp(String clientIp) {
		this.clientIp = clientIp;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}
}
