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
class CaseStaffIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID OFFICER_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID INVESTIGATOR_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000003");
	private static final UUID INVESTIGATOR_DEMO2 = UUID.fromString("b0000001-0000-4000-8000-000000000009");
	private static final UUID OFFICER_W524 = UUID.fromString("b0000001-0000-4000-8000-00000000000a");
	private static final UUID CITIZEN_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W2572 = UUID.fromString("f0000001-0000-4000-8000-000000000003");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private AddCaseStaffHandler addCaseStaffHandler;

	@Autowired
	private RemoveCaseStaffHandler removeCaseStaffHandler;

	@Autowired
	private GetInternalReportCaseDetailQueryHandler detailHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void cleanStaffData() {
		jdbc.update("""
				DELETE FROM case_assignments WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-STAFF-%'
				)
				""");
		jdbc.update("""
				DELETE FROM case_events WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-STAFF-%'
				)
				""");
		jdbc.update("DELETE FROM report_cases WHERE case_code LIKE 'RC-STAFF-%'");
	}

	@Test
	void commanderAddsSupportingStaff() {
		UUID caseId = insertCaseWithPrimary("RC-STAFF-ADD");
		authenticate("commander.ward.demo");

		var detail = addCaseStaffHandler.handle(new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO, null));

		assertThat(detail.caseStaff()).hasSize(2);
		assertThat(detail.caseStaff())
				.anyMatch(m -> INVESTIGATOR_DEMO.equals(m.userId())
						&& CaseAssignmentRole.SUPPORTING.name().equals(m.assignmentRole())
						&& "investigator.demo".equals(m.username()));
		assertThat(eventCount(caseId, "STAFF_ADDED")).isEqualTo(1L);
		assertThat(activeAssignmentCount(caseId, INVESTIGATOR_DEMO)).isEqualTo(1L);
	}

	@Test
	void primaryOfficerCannotAddStaff() {
		UUID caseId = insertCaseWithPrimary("RC-STAFF-PRIMARY-FORBIDDEN");
		authenticate("officer.demo");

		assertThatThrownBy(() -> addCaseStaffHandler.handle(
				new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO, null)))
				.isInstanceOfAny(ValidatorException.class, AuthorizationDeniedException.class);
	}

	@Test
	void commanderCannotRemovePrimary() {
		UUID caseId = insertCaseWithPrimary("RC-STAFF-NO-REMOVE-PRIMARY");
		authenticate("commander.ward.demo");

		assertThatThrownBy(() -> removeCaseStaffHandler.handle(
				new RemoveCaseStaffCommand(caseId, OFFICER_DEMO)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void duplicateStaffRejected() {
		UUID caseId = insertCaseWithPrimary("RC-STAFF-DUP");
		authenticate("commander.ward.demo");
		addCaseStaffHandler.handle(new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO, null));

		assertThatThrownBy(() -> addCaseStaffHandler.handle(
				new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void cannotAddPrimaryViaStaffApi() {
		UUID caseId = insertCaseWithPrimary("RC-STAFF-NO-PRIMARY-POST");
		authenticate("commander.ward.demo");

		assertThatThrownBy(() -> addCaseStaffHandler.handle(
				new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO2, CaseAssignmentRole.PRIMARY.name())))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void commanderRemovesSupportingStaff() {
		UUID caseId = insertCaseWithPrimary("RC-STAFF-REMOVE");
		authenticate("commander.ward.demo");
		addCaseStaffHandler.handle(new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO, null));

		removeCaseStaffHandler.handle(new RemoveCaseStaffCommand(caseId, INVESTIGATOR_DEMO));

		authenticate("commander.ward.demo");
		var detail = detailHandler.handle(caseId);
		assertThat(detail.caseStaff()).hasSize(1);
		assertThat(detail.caseStaff().get(0).userId()).isEqualTo(OFFICER_DEMO);
		assertThat(activeAssignmentCount(caseId, INVESTIGATOR_DEMO)).isZero();
		assertThat(eventCount(caseId, "STAFF_REMOVED")).isEqualTo(1L);
	}

	@Test
	void commanderCanAddStaffFromOtherUnit() {
		UUID caseId = insertCaseWithPrimary("RC-STAFF-OTHER-UNIT");
		authenticate("commander.ward.demo");

		var detail = addCaseStaffHandler.handle(new AddCaseStaffCommand(caseId, OFFICER_W524, null));

		assertThat(detail.caseStaff())
				.anyMatch(m -> OFFICER_W524.equals(m.userId())
						&& CaseAssignmentRole.SUPPORTING.name().equals(m.assignmentRole()));
		assertThat(activeAssignmentCount(caseId, OFFICER_W524)).isEqualTo(1L);
	}

	@Test
	void commanderOutsideWardDenied() {
		UUID caseId = insertCaseWithPrimaryAtWard("RC-STAFF-JURIS", "12", "2572", UNIT_W2572);
		authenticate("commander.ward.demo");

		assertThatThrownBy(() -> addCaseStaffHandler.handle(
				new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void cannotAddCitizenAsStaff() {
		UUID caseId = insertCaseWithPrimary("RC-STAFF-CITIZEN");
		authenticate("commander.ward.demo");

		assertThatThrownBy(() -> addCaseStaffHandler.handle(
				new AddCaseStaffCommand(caseId, CITIZEN_DEMO, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void commanderCanReAddStaffAfterRemove() {
		UUID caseId = insertCaseWithPrimary("RC-STAFF-READD");
		authenticate("commander.ward.demo");
		addCaseStaffHandler.handle(new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO, null));
		removeCaseStaffHandler.handle(new RemoveCaseStaffCommand(caseId, INVESTIGATOR_DEMO));

		addCaseStaffHandler.handle(new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO, null));

		assertThat(activeAssignmentCount(caseId, INVESTIGATOR_DEMO)).isEqualTo(1L);
	}

	@Test
	void detailIncludesCaseStaffList() {
		UUID caseId = insertCaseWithPrimary("RC-STAFF-DETAIL");
		authenticate("commander.ward.demo");
		addCaseStaffHandler.handle(new AddCaseStaffCommand(caseId, INVESTIGATOR_DEMO, null));

		var detail = detailHandler.handle(caseId);
		assertThat(detail.caseStaff()).extracting("assignmentRole")
				.containsExactly(CaseAssignmentRole.PRIMARY.name(), CaseAssignmentRole.SUPPORTING.name());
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
				    handling_unit_id, primary_officer_id, receiving_unit_id, auto_assigned, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				"Staff test case",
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
				null,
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
}
