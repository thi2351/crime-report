package com.crime_report.modules.dispatch.docentities.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

@Repository
public class CaseDispatchAuditJdbcRepository {

	private final JdbcTemplate jdbc;

	public CaseDispatchAuditJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insert(
			UUID id,
			UUID caseId,
			UUID assignedUnitId,
			String reason,
			Instant createdAt) {
		jdbc.update(
				"""
				INSERT INTO case_dispatch_audits (
				    id, case_id, assigned_unit_id, reason, created_at
				) VALUES (?, ?, ?, ?, ?)
				""",
				id,
				caseId,
				assignedUnitId,
				reason,
				Timestamp.from(createdAt));
	}

	public boolean existsByCaseIdAndReason(UUID caseId, String reason) {
		Long count = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_dispatch_audits
				WHERE case_id = ? AND reason = ?
				""",
				Long.class,
				caseId,
				reason);
		return count != null && count > 0;
	}
}
