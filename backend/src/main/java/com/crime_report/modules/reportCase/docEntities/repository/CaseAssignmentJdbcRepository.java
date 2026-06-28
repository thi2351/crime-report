package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.modules.reportCase.domain.CaseAssignmentRole;
import com.crime_report.modules.reportCase.domain.CaseAssignmentRow;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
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

	public int softRemove(UUID caseId, UUID userId, Instant removedAt) {
		return jdbc.update(
				"""
				UPDATE case_assignments
				SET removed_at = ?
				WHERE case_id = ? AND user_id = ? AND removed_at IS NULL
				""",
				Timestamp.from(removedAt),
				caseId,
				userId);
	}

	public boolean isActiveStaff(UUID caseId, UUID userId) {
		Integer count = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_assignments
				WHERE case_id = ? AND user_id = ? AND removed_at IS NULL
				""",
				Integer.class,
				caseId,
				userId);
		return count != null && count > 0;
	}

	public Optional<CaseAssignmentRole> findActiveRole(UUID caseId, UUID userId) {
		List<String> roles = jdbc.query(
				"""
				SELECT assignment_role FROM case_assignments
				WHERE case_id = ? AND user_id = ? AND removed_at IS NULL
				""",
				(rs, rowNum) -> rs.getString("assignment_role"),
				caseId,
				userId);
		if (roles.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(CaseAssignmentRole.valueOf(roles.get(0)));
	}

	public List<CaseAssignmentRow> findActiveByCaseId(UUID caseId) {
		return jdbc.query(
				"""
				SELECT ca.id, ca.case_id, ca.user_id, u.username, ca.assignment_role,
				       ca.added_by_user_id, ab.username AS added_by_username, ca.created_at
				FROM case_assignments ca
				JOIN users u ON u.id = ca.user_id
				JOIN users ab ON ab.id = ca.added_by_user_id
				WHERE ca.case_id = ? AND ca.removed_at IS NULL
				ORDER BY CASE ca.assignment_role WHEN 'PRIMARY' THEN 0 ELSE 1 END, ca.created_at
				""",
				(rs, rowNum) -> new CaseAssignmentRow(
						rs.getObject("id", UUID.class),
						rs.getObject("case_id", UUID.class),
						rs.getObject("user_id", UUID.class),
						rs.getString("username"),
						CaseAssignmentRole.valueOf(rs.getString("assignment_role")),
						rs.getObject("added_by_user_id", UUID.class),
						rs.getString("added_by_username"),
						rs.getTimestamp("created_at").toInstant()),
				caseId);
	}

	public void insertSupporting(UUID caseId, UUID userId, UUID addedByUserId, Instant createdAt) {
		jdbc.update(
				"""
				INSERT INTO case_assignments (
				    id, case_id, user_id, assignment_role, added_by_user_id, created_at
				) VALUES (?, ?, ?, ?, ?, ?)
				""",
				UUID.randomUUID(),
				caseId,
				userId,
				CaseAssignmentRole.SUPPORTING.name(),
				addedByUserId,
				Timestamp.from(createdAt));
	}
}
