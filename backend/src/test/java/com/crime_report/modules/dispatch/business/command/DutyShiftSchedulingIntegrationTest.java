package com.crime_report.modules.dispatch.business.command;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.shared.exception.DutyShiftErrors;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DutyShiftSchedulingIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W2572 = UUID.fromString("f0000001-0000-4000-8000-000000000003");
	private static final UUID INVESTIGATOR_DEMO3_ID = UUID.fromString("b0000001-0000-4000-8000-000000000012");
	private static final UUID OFFICER_BANCO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000014");
	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");

	private static final Instant SHIFT_START = Instant.parse("2030-01-01T00:00:00Z");
	private static final Instant SHIFT_END = Instant.parse("2030-06-01T00:00:00Z");
	private static final Instant SHIFT_END_UPDATED = Instant.parse("2030-07-01T00:00:00Z");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private CreateDutyShiftHandler createHandler;

	@Autowired
	private UpdateDutyShiftHandler updateHandler;

	@Autowired
	private DeleteDutyShiftHandler deleteHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@AfterEach
	void tearDown() {
		TestSecurityContext.clear();
		jdbc.update("DELETE FROM case_dispatch_audits WHERE duty_shift_id IN (SELECT id FROM duty_shifts WHERE starts_at >= ?)",
				Timestamp.from(SHIFT_START));
		jdbc.update("DELETE FROM duty_shifts WHERE starts_at >= ?", Timestamp.from(SHIFT_START));
	}

	@Test
	void commanderCanCreateUpdateAndDeleteShift() {
		authenticate("commander.ward.demo");
		var created = createHandler.handle(new CreateDutyShiftCommand(
				UNIT_W7948,
				INVESTIGATOR_DEMO3_ID,
				"INVESTIGATOR",
				SHIFT_START,
				SHIFT_END));
		assertThat(created.id()).isNotNull();
		assertThat(created.unitId()).isEqualTo(UNIT_W7948);
		assertThat(created.provinceCode()).isEqualTo("12");
		assertThat(created.wardCode()).isEqualTo("7948");

		var updated = updateHandler.handle(new UpdateDutyShiftCommand(
				created.id(), SHIFT_START, SHIFT_END_UPDATED));
		assertThat(updated.endsAt()).isEqualTo(SHIFT_END_UPDATED);

		deleteHandler.handle(new DeleteDutyShiftCommand(created.id()));
		assertThat(jdbc.queryForObject(
				"SELECT COUNT(*) FROM duty_shifts WHERE id = ?", Long.class, created.id()))
				.isZero();
	}

	@Test
	void adminCanCreateShiftInAnotherProvinceUnit() {
		authenticate("admin.demo");
		var created = createHandler.handle(new CreateDutyShiftCommand(
				UNIT_W2572,
				OFFICER_BANCO_ID,
				"DUTY_OFFICER",
				SHIFT_START,
				SHIFT_END));
		assertThat(created.unitId()).isEqualTo(UNIT_W2572);
	}

	@Test
	void commanderOutOfScopeGetsForbidden() {
		authenticate("commander.ward.demo");
		assertThatThrownBy(() -> createHandler.handle(new CreateDutyShiftCommand(
				UNIT_W2572,
				OFFICER_BANCO_ID,
				"DUTY_OFFICER",
				SHIFT_START,
				SHIFT_END)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void readOnlyOfficerGetsForbidden() {
		authenticate("officer.demo");
		assertThatThrownBy(() -> createHandler.handle(new CreateDutyShiftCommand(
				UNIT_W7948,
				INVESTIGATOR_DEMO3_ID,
				"INVESTIGATOR",
				SHIFT_START,
				SHIFT_END)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void officerNotInUnitReturnsBadRequest() {
		authenticate("commander.ward.demo");
		assertThatThrownBy(() -> createHandler.handle(new CreateDutyShiftCommand(
				UNIT_W7948,
				OFFICER_BANCO_ID,
				"DUTY_OFFICER",
				SHIFT_START,
				SHIFT_END)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> {
					assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(((ValidatorException) ex).getErrors())
							.contains(DutyShiftErrors.DUTY_SHIFT_OFFICER_NOT_IN_UNIT);
				});
	}

	@Test
	void overlappingShiftReturnsBadRequest() {
		authenticate("commander.ward.demo");
		createHandler.handle(new CreateDutyShiftCommand(
				UNIT_W7948,
				INVESTIGATOR_DEMO3_ID,
				"INVESTIGATOR",
				SHIFT_START,
				SHIFT_END));
		assertThatThrownBy(() -> createHandler.handle(new CreateDutyShiftCommand(
				UNIT_W7948,
				INVESTIGATOR_DEMO3_ID,
				"INVESTIGATOR",
				Instant.parse("2030-03-01T00:00:00Z"),
				Instant.parse("2030-09-01T00:00:00Z"))))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> {
					assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(((ValidatorException) ex).getErrors())
							.contains(DutyShiftErrors.DUTY_SHIFT_OVERLAP);
				});
	}

	@Test
	void invalidTimeRangeReturnsBadRequest() {
		authenticate("commander.ward.demo");
		assertThatThrownBy(() -> createHandler.handle(new CreateDutyShiftCommand(
				UNIT_W7948,
				INVESTIGATOR_DEMO3_ID,
				"INVESTIGATOR",
				SHIFT_END,
				SHIFT_START)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> {
					assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(((ValidatorException) ex).getErrors())
							.contains(DutyShiftErrors.DUTY_SHIFT_INVALID_TIME_RANGE);
				});
	}

	@Test
	void deleteReferencedByAuditReturnsConflict() {
		authenticate("commander.ward.demo");
		var created = createHandler.handle(new CreateDutyShiftCommand(
				UNIT_W7948,
				INVESTIGATOR_DEMO3_ID,
				"INVESTIGATOR",
				SHIFT_START,
				SHIFT_END));
		UUID caseId = UUID.randomUUID();
		insertReportCase(caseId, "RC-SHIFT-AUDIT", "12", "7948", Instant.parse("2030-02-01T00:00:00Z"));
		jdbc.update(
				"""
				INSERT INTO case_dispatch_audits (
				    id, case_id, duty_shift_id, assigned_officer_id, assigned_unit_id,
				    reason, open_case_count, created_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				""",
				UUID.randomUUID(),
				caseId,
				created.id(),
				INVESTIGATOR_DEMO3_ID,
				UNIT_W7948,
				"MANUAL",
				0,
				Timestamp.from(Instant.parse("2030-02-01T00:00:00Z")));
		assertThatThrownBy(() -> deleteHandler.handle(new DeleteDutyShiftCommand(created.id())))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> {
					assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(((ValidatorException) ex).getErrors())
							.contains(DutyShiftErrors.DUTY_SHIFT_REFERENCED_BY_AUDIT);
				});
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private void insertReportCase(UUID caseId, String caseCode, String provinceCode, String wardCode, Instant reportedAt) {
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text, incident_location,
				    version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ST_SetSRID(ST_MakePoint(106.7, 10.8), 4326)::geography, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				"Duty shift audit test",
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt),
				"NEW",
				50,
				"MEDIUM",
				"Preliminary",
				provinceCode,
				wardCode,
				"Test address",
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
	}
}
