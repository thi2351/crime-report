package com.crime_report.testsupport;

import com.crime_report.modules.reportCase.lifecycle.CaseAssignmentRole;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

/** Seeds queued / unit-queue report cases for integration tests. */
public final class QueuedCaseTestFixtures {

	public static final UUID DEFAULT_CATEGORY_ID =
			UUID.fromString("e0000001-0000-4000-8000-000000000001");

	private QueuedCaseTestFixtures() {
	}

	public static UUID insertQueuedCase(
			JdbcTemplate jdbc,
			String caseCode,
			UUID handlingUnitId,
			UUID receivingUnitId,
			String wardCode) {
		return insertQueuedCase(
				jdbc, caseCode, handlingUnitId, receivingUnitId, wardCode, null, "access policy test");
	}

	public static UUID insertQueuedCase(
			JdbcTemplate jdbc,
			String caseCode,
			UUID handlingUnitId,
			UUID receivingUnitId,
			String wardCode,
			UUID primaryOfficerId,
			String description) {
		return insertCase(
				jdbc,
				caseCode,
				InternalCaseStatus.NEW,
				handlingUnitId,
				receivingUnitId,
				wardCode,
				primaryOfficerId,
				description);
	}

	public static UUID insertCase(
			JdbcTemplate jdbc,
			String caseCode,
			InternalCaseStatus status,
			UUID handlingUnitId,
			UUID receivingUnitId,
			String wardCode,
			UUID primaryOfficerId,
			String description) {
		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-06-27T08:00:00Z");
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at,
				    status, has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    handling_unit_id, receiving_unit_id,
				    auto_assigned, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				DEFAULT_CATEGORY_ID,
				description,
				Timestamp.from(now),
				Timestamp.from(now),
				status.name(),
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				"12",
				wardCode,
				"Test address",
				handlingUnitId,
				receivingUnitId,
				false,
				1,
				Timestamp.from(now),
				Timestamp.from(now));
		if (primaryOfficerId != null) {
			seedPrimaryAssignment(jdbc, caseId, primaryOfficerId, now);
		}
		return caseId;
	}

	public static UUID insertUnitQueueCase(
			JdbcTemplate jdbc,
			String caseCode,
			InternalCaseStatus status,
			UUID handlingUnitId,
			UUID primaryOfficerId,
			int urgencyScore,
			Instant reportedAt,
			String description) {
		UUID caseId = UUID.randomUUID();
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    handling_unit_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				DEFAULT_CATEGORY_ID,
				description,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt),
				status.name(),
				false,
				false,
				false,
				urgencyScore,
				"MEDIUM",
				"Preliminary",
				"12",
				"7948",
				"Test address",
				handlingUnitId,
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
		if (primaryOfficerId != null) {
			seedPrimaryAssignment(jdbc, caseId, primaryOfficerId, reportedAt);
		}
		return caseId;
	}

	private static void seedPrimaryAssignment(
			JdbcTemplate jdbc, UUID caseId, UUID primaryOfficerId, Instant createdAt) {
		jdbc.update(
				"""
				INSERT INTO case_assignments (
				    id, case_id, user_id, assignment_role, added_by_user_id, created_at
				) VALUES (?, ?, ?, ?, ?, ?)
				""",
				UUID.randomUUID(),
				caseId,
				primaryOfficerId,
				CaseAssignmentRole.PRIMARY.name(),
				primaryOfficerId,
				Timestamp.from(createdAt));
	}
}
