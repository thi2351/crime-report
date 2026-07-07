package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.business.query.GetInternalReportCaseDetailQueryHandler;
import com.crime_report.modules.reportCase.domain.CaseAssignmentRole;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class CommanderCaseStaffOverrideIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID OFFICER_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID INVESTIGATOR_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000003");
	private static final UUID INVESTIGATOR_DEMO2 = UUID.fromString("b0000001-0000-4000-8000-000000000009");
	private static final UUID CITIZEN_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W2572 = UUID.fromString("f0000001-0000-4000-8000-000000000003");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private AssignCaseHandler assignCaseHandler;

	@Autowired
	private AddCaseStaffHandler addCaseStaffHandler;

	@Autowired
	private GetInternalReportCaseDetailQueryHandler detailHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void cleanData() {
		jdbc.update("""
				DELETE FROM case_assignments WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-OVERRIDE-%'
				)
				""");
		jdbc.update("""
				DELETE FROM case_events WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-OVERRIDE-%'
				)
				""");
		jdbc.update("DELETE FROM report_cases WHERE case_code LIKE 'RC-OVERRIDE-%'");
	}

	@Test
	void commanderReassignsPrimary() {
		UUID caseId = insertCaseWithPrimary("RC-OVERRIDE-REASSIGN");
		authenticate("commander.ward.demo");

		assignCaseHandler.handle(new AssignCaseCommand(caseId, INVESTIGATOR_DEMO, 1, null));

		assertThat(primaryOfficerId(caseId)).isEqualTo(INVESTIGATOR_DEMO);
		assertThat(activePrimaryCount(caseId, INVESTIGATOR_DEMO)).isEqualTo(1L);
		assertThat(activeAssignmentCount(caseId, OFFICER_DEMO)).isZero();
		assertThat(eventCount(caseId, "PRIMARY_REASSIGNED")).isEqualTo(1L);

		var detail = detailHandler.handle(caseId);
		assertThat(detail.caseStaff())
				.anyMatch(m -> INVESTIGATOR_DEMO.equals(m.userId())
						&& CaseAssignmentRole.PRIMARY.name().equals(m.assignmentRole()));
	}

	@Test
	void commanderAssignsPrimaryOnUnclaimedCase() {
		UUID caseId = insertQueuedCase("RC-OVERRIDE-UNCLAIMED");
		authenticate("commander.ward.demo");

		assignCaseHandler.handle(new AssignCaseCommand(caseId, INVESTIGATOR_DEMO, 1, null));

		assertThat(primaryOfficerId(caseId)).isEqualTo(INVESTIGATOR_DEMO);
		assertThat(caseStatus(caseId)).isEqualTo(InternalCaseStatus.NEW.name());
		assertThat(activePrimaryCount(caseId, INVESTIGATOR_DEMO)).isEqualTo(1L);
		assertThat(eventCount(caseId, "STAFF_ADDED")).isEqualTo(1L);
	}

	@Test
	void primaryOfficerCannotReassign() {
		UUID caseId = insertCaseWithPrimary("RC-OVERRIDE-PRIMARY-FORBIDDEN");
		authenticate("officer.demo");

		assertThatThrownBy(() -> assignCaseHandler.handle(
				new AssignCaseCommand(caseId, INVESTIGATOR_DEMO, 1, null)))
				.isInstanceOfAny(ValidatorException.class, AuthorizationDeniedException.class);
	}

	@Test
	void commanderOutsideWardDeniedForReassign() {
		UUID caseId = insertCaseWithPrimaryAtWard("RC-OVERRIDE-JURIS", "12", "2572", UNIT_W2572);
		authenticate("commander.ward.demo");

		assertThatThrownBy(() -> assignCaseHandler.handle(
				new AssignCaseCommand(caseId, INVESTIGATOR_DEMO, 1, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void cannotAssignSamePrimaryTwice() {
		UUID caseId = insertCaseWithPrimary("RC-OVERRIDE-SAME");
		authenticate("commander.ward.demo");

		assertThatThrownBy(() -> assignCaseHandler.handle(
				new AssignCaseCommand(caseId, OFFICER_DEMO, 1, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void cannotAssignCitizenAsPrimary() {
		UUID caseId = insertQueuedCase("RC-OVERRIDE-CITIZEN");
		authenticate("commander.ward.demo");

		assertThatThrownBy(() -> assignCaseHandler.handle(
				new AssignCaseCommand(caseId, CITIZEN_DEMO, 1, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void versionConflictOnStaleAssign() {
		UUID caseId = insertCaseWithPrimary("RC-OVERRIDE-VERSION");
		authenticate("commander.ward.demo");

		assertThatThrownBy(() -> assignCaseHandler.handle(
				new AssignCaseCommand(caseId, INVESTIGATOR_DEMO, 99, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void reassignPromotesSupportingOfficer() {
		UUID caseId = insertCaseWithPrimary("RC-OVERRIDE-PROMOTE");
		authenticate("commander.ward.demo");
		addCaseStaffHandler.handle(new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO2, null));

		assignCaseHandler.handle(new AssignCaseCommand(caseId, INVESTIGATOR_DEMO2, 1, null));

		assertThat(primaryOfficerId(caseId)).isEqualTo(INVESTIGATOR_DEMO2);
		assertThat(activePrimaryCount(caseId, INVESTIGATOR_DEMO2)).isEqualTo(1L);
		assertThat(activeAssignmentCount(caseId, INVESTIGATOR_DEMO2)).isEqualTo(1L);
	}

	@Test
	void provinceCommanderReassignsPrimaryInProvince() {
		UUID caseId = insertCaseWithPrimaryAtWard("RC-OVERRIDE-PROV", "12", "2572", UNIT_W2572);
		authenticate("commander.province.demo");

		assignCaseHandler.handle(new AssignCaseCommand(caseId, INVESTIGATOR_DEMO, 1, null));

		assertThat(primaryOfficerId(caseId)).isEqualTo(INVESTIGATOR_DEMO);
		assertThat(activePrimaryCount(caseId, INVESTIGATOR_DEMO)).isEqualTo(1L);
	}

	@Test
	void commanderReassignsAndAddsSupporting() {
		UUID caseId = insertCaseWithPrimary("RC-OVERRIDE-FULL-FLOW");
		authenticate("commander.ward.demo");

		assignCaseHandler.handle(new AssignCaseCommand(caseId, INVESTIGATOR_DEMO, 1, null));
		addCaseStaffHandler.handle(new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO2, null));

		var detail = detailHandler.handle(caseId);
		assertThat(detail.caseStaff()).hasSize(2);
		assertThat(detail.caseStaff())
				.anyMatch(m -> INVESTIGATOR_DEMO.equals(m.userId())
						&& CaseAssignmentRole.PRIMARY.name().equals(m.assignmentRole()));
		assertThat(detail.caseStaff())
				.anyMatch(m -> INVESTIGATOR_DEMO2.equals(m.userId())
						&& CaseAssignmentRole.SUPPORTING.name().equals(m.assignmentRole()));
	}

	private UUID insertCaseWithPrimary(String caseCode) {
		return insertCaseWithPrimaryAtWard(caseCode, "12", "7948", UNIT_W7948);
	}

	private UUID insertCaseWithPrimaryAtWard(
			String caseCode, String province, String ward, UUID handlingUnitId) {
		UUID caseId = insertQueuedCase(caseCode, province, ward, handlingUnitId);
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, OFFICER_DEMO);
		jdbc.update(
				"UPDATE report_cases SET status = ? WHERE id = ?",
				InternalCaseStatus.VERIFYING.name(),
				caseId);
		return caseId;
	}

	private UUID insertQueuedCase(String caseCode) {
		return insertQueuedCase(caseCode, "12", "7948", UNIT_W7948);
	}

	private UUID insertQueuedCase(String caseCode, String province, String ward, UUID handlingUnitId) {
		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    handling_unit_id, receiving_unit_id, auto_assigned, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				"Override test case",
				Timestamp.from(now),
				Timestamp.from(now),
				InternalCaseStatus.NEW.name(),
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				province,
				ward,
				"Test",
				handlingUnitId,
				handlingUnitId,
				false,
				1,
				Timestamp.from(now),
				Timestamp.from(now));
		return caseId;
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private UUID primaryOfficerId(UUID caseId) {
		return jdbc.queryForObject(
				"""
				SELECT user_id FROM case_assignments
				WHERE case_id = ? AND assignment_role = 'PRIMARY' AND removed_at IS NULL
				""",
				UUID.class,
				caseId);
	}

	private String caseStatus(UUID caseId) {
		return jdbc.queryForObject(
				"SELECT status FROM report_cases WHERE id = ?",
				String.class,
				caseId);
	}

	private Long eventCount(UUID caseId, String eventType) {
		return jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = ?",
				Long.class,
				caseId,
				eventType);
	}

	private Long activeAssignmentCount(UUID caseId, UUID userId) {
		return jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_assignments
				WHERE case_id = ? AND user_id = ? AND removed_at IS NULL
				""",
				Long.class,
				caseId,
				userId);
	}

	private Long activePrimaryCount(UUID caseId, UUID userId) {
		return jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_assignments
				WHERE case_id = ? AND user_id = ? AND assignment_role = 'PRIMARY' AND removed_at IS NULL
				""",
				Long.class,
				caseId,
				userId);
	}
}
