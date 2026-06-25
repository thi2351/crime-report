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
			UUID dutyShiftId,
			UUID assignedOfficerId,
			UUID assignedUnitId,
			String reason,
			Integer openCaseCount,
			Instant createdAt) {
		jdbc.update(
				"""
				INSERT INTO case_dispatch_audits (
				    id, case_id, duty_shift_id, assigned_officer_id, assigned_unit_id,
				    reason, open_case_count, created_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				""",
				id,
				caseId,
				dutyShiftId,
				assignedOfficerId,
				assignedUnitId,
				reason,
				openCaseCount,
				Timestamp.from(createdAt));
	}

	public long countByCaseId(UUID caseId) {
		Long count = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_dispatch_audits WHERE case_id = ?",
				Long.class,
				caseId);
		return count == null ? 0 : count;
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
