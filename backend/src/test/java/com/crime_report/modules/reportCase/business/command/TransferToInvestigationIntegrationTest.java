package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.business.query.GetInvestigationTargetUnitsQueryHandler;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.shared.job.JobPayload;
import com.crime_report.shared.job.JobQueue;
import com.crime_report.shared.job.JobType;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:transfer_investigation_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class TransferToInvestigationIntegrationTest {

	private static final UUID CATEGORY_SOCIAL_ORDER = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID CATEGORY_CYBER = UUID.fromString("e0000001-0000-4000-8000-000000000004");
	private static final UUID UNIT_PA05 = UUID.fromString("f0000001-0000-4000-8000-000000000006");
	private static final UUID OFFICER_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID WARD_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID PROVINCE_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000002");

	@MockitoBean
	private JobQueue jobQueue;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private ChangeCaseStatusHandler changeCaseStatusHandler;

	@Autowired
	private GetInvestigationTargetUnitsQueryHandler investigationTargetUnitsHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	private static final Instant ACTIVE_SHIFT_END = Instant.parse("2027-01-01T00:00:00Z");

	@AfterEach
	void restoreInvestigationOfficeDutyShifts() {
		jdbc.update(
				"""
				UPDATE duty_shifts
				SET ends_at = ?
				WHERE unit_id IN (?, ?) AND role_on_duty = 'INVESTIGATOR'
				""",
				Timestamp.from(ACTIVE_SHIFT_END),
				UNIT_PA05,
				UUID.fromString("f0000001-0000-4000-8000-000000000007"));
	}

	@Test
	void assignedOfficerTransfersVerifyingCaseToInvestigationUnit() {
		authenticate("officer.demo");

		UUID caseId = UUID.randomUUID();
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(
				caseId, "RC-XFER-001", CATEGORY_CYBER, InternalCaseStatus.VERIFYING,
				WARD_UNIT_ID, OFFICER_DEMO_ID, 1, reportedAt);

		var command = new ChangeCaseStatusCommand(
				caseId,
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				"Chuyển sang điều tra",
				1,
				null,
				UNIT_PA05);
		changeCaseStatusHandler.handle(command);

		String status = jdbc.queryForObject("SELECT status FROM report_cases WHERE id = ?", String.class, caseId);
		UUID unitId = jdbc.queryForObject(
				"SELECT handling_unit_id FROM report_cases WHERE id = ?", UUID.class, caseId);
		UUID receivingUnitId = jdbc.queryForObject(
				"SELECT receiving_unit_id FROM report_cases WHERE id = ?", UUID.class, caseId);
		UUID officerId = jdbc.queryForObject(
				"SELECT primary_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId);
		Integer version = jdbc.queryForObject("SELECT version FROM report_cases WHERE id = ?", Integer.class, caseId);
		Long statusEventCount = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_events
				WHERE case_id = ? AND event_type = 'STATUS_CHANGED'
				  AND payload LIKE '%"toStatus":"TRANSFERRED_TO_INVESTIGATION"%'
				""",
				Long.class,
				caseId);
		Long handoffEventCount = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_events
				WHERE case_id = ? AND event_type = 'INVESTIGATION_HANDOFF'
				""",
				Long.class,
				caseId);

		assertThat(status).isEqualTo(InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name());
		assertThat(unitId).isEqualTo(UNIT_PA05);
		assertThat(receivingUnitId).isEqualTo(WARD_UNIT_ID);
		assertThat(officerId).isNull();
		assertThat(version).isEqualTo(2);
		assertThat(statusEventCount).isEqualTo(1L);
		assertThat(handoffEventCount).isEqualTo(1L);

		ArgumentCaptor<JobPayload> payloadCaptor = ArgumentCaptor.forClass(JobPayload.class);
		verify(jobQueue).enqueue(payloadCaptor.capture());
		assertThat(payloadCaptor.getValue().type()).isEqualTo(JobType.UNIT_STAFF_CASE);
		assertThat(payloadCaptor.getValue().referenceId()).isEqualTo(caseId.toString());
	}

	@Test
	void transferFromNewStatusIsRejected() {
		authenticate("officer.demo");

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(
				caseId, "RC-XFER-BAD", CATEGORY_CYBER, InternalCaseStatus.NEW,
				WARD_UNIT_ID, OFFICER_DEMO_ID, 1, now);

		var command = new ChangeCaseStatusCommand(
				caseId,
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				"Transfer",
				1,
				null,
				UNIT_PA05);

		assertThatThrownBy(() -> changeCaseStatusHandler.handle(command))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.BAD_REQUEST.value()));
	}

	@Test
	void unassignedOfficerCannotTransfer() {
		authenticate("officer.demo2");

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(caseId, "RC-XFER-403", InternalCaseStatus.VERIFYING, WARD_UNIT_ID, OFFICER_DEMO_ID, 1, now);

		var command = new ChangeCaseStatusCommand(
				caseId,
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				"Transfer",
				1,
				null,
				UNIT_PA05);

		assertThatThrownBy(() -> changeCaseStatusHandler.handle(command))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.FORBIDDEN.value()));
	}

	@Test
	void transferRequiresAssignedUnitId() {
		authenticate("officer.demo");

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(caseId, "RC-XFER-NOUNIT", InternalCaseStatus.VERIFYING, WARD_UNIT_ID, OFFICER_DEMO_ID, 1, now);

		var command = new ChangeCaseStatusCommand(
				caseId,
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				"Transfer",
				1,
				null,
				null);

		assertThatThrownBy(() -> changeCaseStatusHandler.handle(command))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.BAD_REQUEST.value()));
	}

	@Test
	void staleVersionReturnsConflict() {
		authenticate("officer.demo");

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(
				caseId, "RC-XFER-VER", CATEGORY_CYBER, InternalCaseStatus.VERIFYING,
				WARD_UNIT_ID, OFFICER_DEMO_ID, 2, now);

		var command = new ChangeCaseStatusCommand(
				caseId,
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				"Transfer",
				1,
				null,
				UNIT_PA05);

		assertThatThrownBy(() -> changeCaseStatusHandler.handle(command))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.BAD_REQUEST.value()));
	}

	@Test
	void transferRejectedWhenTargetNotCategoryMatched() {
		authenticate("officer.demo");

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(
				caseId, "RC-XFER-BADUNIT", CATEGORY_CYBER, InternalCaseStatus.VERIFYING,
				WARD_UNIT_ID, OFFICER_DEMO_ID, 1, now);

		var command = new ChangeCaseStatusCommand(
				caseId,
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				"Transfer",
				1,
				null,
				PROVINCE_UNIT_ID);

		assertThatThrownBy(() -> changeCaseStatusHandler.handle(command))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.BAD_REQUEST.value()))
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.anyMatch(err -> "not_allowed".equals(err.code())));
	}

	@Test
	void transferRejectedWhenNoOnDutyInvestigatorAtTargetUnit() {
		authenticate("officer.demo");

		jdbc.update(
				"UPDATE duty_shifts SET ends_at = ? WHERE unit_id = ?",
				Timestamp.from(Instant.parse("2020-01-01T00:00:00Z")),
				UNIT_PA05);

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(
				caseId, "RC-XFER-NOINV", CATEGORY_CYBER, InternalCaseStatus.VERIFYING,
				WARD_UNIT_ID, OFFICER_DEMO_ID, 1, now);

		var command = new ChangeCaseStatusCommand(
				caseId,
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				"Transfer",
				1,
				null,
				UNIT_PA05);

		assertThatThrownBy(() -> changeCaseStatusHandler.handle(command))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.BAD_REQUEST.value()))
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.anyMatch(err -> "no_on_duty_investigator".equals(err.code())));
	}

	@Test
	void officerListsInvestigationUnitsByCategoryNotOnDuty() {
		authenticate("officer.demo");

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(
				caseId, "RC-XFER-LIST", CATEGORY_CYBER, InternalCaseStatus.VERIFYING,
				WARD_UNIT_ID, OFFICER_DEMO_ID, 1, now);

		var units = investigationTargetUnitsHandler.handle(caseId);

		assertThat(units).extracting(u -> u.code()).containsExactly("UNIT-PA05");
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private void insertReportCase(
			UUID caseId,
			String caseCode,
			InternalCaseStatus status,
			UUID assignedUnitId,
			UUID assignedOfficerId,
			int version,
			Instant reportedAt) {
		insertReportCase(caseId, caseCode, CATEGORY_SOCIAL_ORDER, status, assignedUnitId, assignedOfficerId, version, reportedAt);
	}

	private void insertReportCase(
			UUID caseId,
			String caseCode,
			UUID categoryId,
			InternalCaseStatus status,
			UUID assignedUnitId,
			UUID assignedOfficerId,
			int version,
			Instant reportedAt) {
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    handling_unit_id, primary_officer_id, receiving_unit_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				categoryId,
				"Transfer integration test case",
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt),
				status.name(),
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				"12",
				"7948",
				"Test address",
				assignedUnitId,
				assignedOfficerId,
				assignedUnitId,
				version,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
		if (assignedOfficerId != null) {
			CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, assignedOfficerId);
		}
	}
}
