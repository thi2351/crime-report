package com.crime_report.testsupport;

import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

/**
 * Seeds {@code case_assignments} rows for integration tests that previously relied on
 * unit-jurisdiction-only mutate access.
 */
public final class CaseStaffTestFixtures {

	private CaseStaffTestFixtures() {
	}

	public static void seedPrimaryStaff(JdbcTemplate jdbc, UUID caseId, UUID officerId) {
		Instant now = Instant.now();
		jdbc.update(
				"UPDATE report_cases SET primary_officer_id = ? WHERE id = ?",
				officerId,
				caseId);
		jdbc.update(
				"""
				INSERT INTO case_assignments (
				    id, case_id, user_id, assignment_role, added_by_user_id, created_at
				) VALUES (?, ?, ?, 'PRIMARY', ?, ?)
				""",
				UUID.randomUUID(),
				caseId,
				officerId,
				officerId,
				Timestamp.from(now));
	}
}
