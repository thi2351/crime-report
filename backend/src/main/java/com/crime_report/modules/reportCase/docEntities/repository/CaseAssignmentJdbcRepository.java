package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.modules.reportCase.domain.CaseAssignmentRole;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

@Repository
public class CaseAssignmentJdbcRepository {

	private final JdbcTemplate jdbc;

	public CaseAssignmentJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insertPrimary(UUID caseId, UUID userId, UUID addedByUserId, Instant createdAt) {
		jdbc.update(
				"""
				INSERT INTO case_assignments (
				    id, case_id, user_id, assignment_role, added_by_user_id, created_at
				) VALUES (?, ?, ?, ?, ?, ?)
				""",
				UUID.randomUUID(),
				caseId,
				userId,
				CaseAssignmentRole.PRIMARY.name(),
				addedByUserId,
				Timestamp.from(createdAt));
	}

	public int softRemoveAllActive(UUID caseId, Instant removedAt) {
		return jdbc.update(
				"""
				UPDATE case_assignments
				SET removed_at = ?
				WHERE case_id = ? AND removed_at IS NULL
				""",
				Timestamp.from(removedAt),
				caseId);
	}
}
