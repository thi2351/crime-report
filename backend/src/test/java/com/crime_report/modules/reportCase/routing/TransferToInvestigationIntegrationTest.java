package com.crime_report.modules.reportCase.routing;

import com.crime_report.modules.reportCase.lifecycle.ChangeCaseStatusCommand;
import com.crime_report.modules.reportCase.lifecycle.ChangeCaseStatusHandler;
import com.crime_report.modules.reportCase.lifecycle.ClaimCaseCommand;
import com.crime_report.modules.reportCase.lifecycle.ClaimCaseHandler;
import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.routing.GetInvestigationTargetUnitsQueryHandler;
import com.crime_report.modules.reportCase.routing.InvestigationTargetScope;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:transfer_investigation_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class TransferToInvestigationIntegrationTest {

	private static final UUID CATEGORY_SOCIAL_ORDER = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID CATEGORY_CYBER = UUID.fromString("e0000001-0000-4000-8000-000000000004");
	private static final UUID UNIT_PA05 = UUID.fromString("f0000001-0000-4000-8000-000000000006");
	private static final UUID UNIT_INV_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000008");
	private static final UUID OFFICER_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID INVESTIGATOR_CYBER_ID = UUID.fromString("b0000001-0000-4000-8000-000000000018");
	private static final UUID WARD_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID PROVINCE_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000002");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private ChangeCaseStatusHandler changeCaseStatusHandler;

	@Autowired
	private InitiateInvestigationHandoffHandler initiateInvestigationHandoffHandler;

	@Autowired
	private AcceptCaseRoutingRequestHandler acceptCaseRoutingRequestHandler;

	@Autowired
	private ClaimCaseHandler claimCaseHandler;

	@Autowired
	private RejectCaseRoutingRequestHandler rejectCaseRoutingRequestHandler;

	@Autowired
	private GetInvestigationTargetUnitsQueryHandler investigationTargetUnitsHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	private static final Instant ACTIVE_SHIFT_END = Instant.parse("2027-01-01T00:00:00Z");

	@BeforeEach
	void cleanRoutingData() {
		jdbc.update("""
				DELETE FROM case_events WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-XFER-%'
				)
				""");
		jdbc.update("DELETE FROM case_routing_requests");
		jdbc.update("DELETE FROM case_dispatch_audits");
		jdbc.update("""
				DELETE FROM case_assignments WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-XFER-%'
				)
				""");
		jdbc.update("DELETE FROM report_cases WHERE case_code LIKE 'RC-XFER-%'");
	}

	@AfterEach
	void restoreInvestigationOfficeDutyShifts() {
		jdbc.update(
				"""
				UPDATE duty_shifts
				SET ends_at = ?
				WHERE unit_id IN (?, ?, ?) AND role_on_duty = 'INVESTIGATOR'
				""",
				Timestamp.from(ACTIVE_SHIFT_END),
				UNIT_PA05,
				UNIT_INV_W7948,
				UUID.fromString("f0000001-0000-4000-8000-000000000007"));
	}

	@Test
	void directStatusPatchIsRejected() {
		authenticate("officer.demo");

		UUID caseId = insertCase("RC-XFER-BLOCK", CATEGORY_CYBER, InternalCaseStatus.VERIFYING, 1);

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
						.anyMatch(err -> "requires_accept".equals(err.code())));
	}

	@Test
	void capOfficerInitiatesProvincialHandoffAndTargetAccepts() {
		UUID caseId = insertCase("RC-XFER-PROV", CATEGORY_CYBER, InternalCaseStatus.VERIFYING, 1);
		authenticate("officer.demo");

		UUID routingRequestId = initiateInvestigationHandoffHandler.handle(
				new InitiateInvestigationHandoffCommand(caseId, UNIT_PA05, "Chuyển sang PA05", 1));

		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.WAITING_FOR_TRANSFER.name());
		assertThat(loadRoutingType(routingRequestId)).isEqualTo("INVESTIGATION");
		assertThat(loadReceivingUnitId(caseId)).isEqualTo(WARD_UNIT_ID);

		authenticate("investigator.p12.cyber");
		acceptCaseRoutingRequestHandler.handle(new AcceptCaseRoutingRequestCommand(routingRequestId));

		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name());
		assertThat(loadHandlingUnitId(caseId)).isEqualTo(UNIT_PA05);
		assertThat(loadReceivingUnitId(caseId)).isEqualTo(WARD_UNIT_ID);
		assertThat(loadPrimaryOfficerId(caseId)).isNull();
		assertThat(eventCount(caseId, "INVESTIGATION_HANDOFF")).isEqualTo(1L);
		assertThat(eventCount(caseId, "UNIT_TRANSFERRED")).isZero();
		assertThat(eventCount(caseId, "ROUTING_ACCEPTED")).isZero();
		assertThat(eventCount(caseId, "CASE_QUEUED")).isZero();
		assertThat(eventCount(caseId, "STATUS_CHANGED")).isGreaterThanOrEqualTo(1L);

		var claimed = claimCaseHandler.handle(new ClaimCaseCommand(caseId));
		assertThat(claimed.status()).isEqualTo(InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name());
		assertThat(loadPrimaryOfficerId(caseId)).isEqualTo(INVESTIGATOR_CYBER_ID);
		assertThat(primaryAssignmentExists(caseId, INVESTIGATOR_CYBER_ID)).isTrue();
		assertThat(eventCount(caseId, "CASE_CLAIMED")).isEqualTo(1L);
	}

	@Test
	void capOfficerInitiatesWardHandoffAndTargetAccepts() {
		UUID caseId = insertCase("RC-XFER-WARD", CATEGORY_SOCIAL_ORDER, InternalCaseStatus.VERIFYING, 1);
		authenticate("officer.demo");

		UUID routingRequestId = initiateInvestigationHandoffHandler.handle(
				new InitiateInvestigationHandoffCommand(caseId, UNIT_INV_W7948, "Chuyển phòng ĐT phường", 1));

		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.WAITING_FOR_TRANSFER.name());

		authenticate("investigator.demo3");
		acceptCaseRoutingRequestHandler.handle(new AcceptCaseRoutingRequestCommand(routingRequestId));

		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name());
		assertThat(loadHandlingUnitId(caseId)).isEqualTo(UNIT_INV_W7948);
	}

	@Test
	void rejectRestoresVerifyingWithPrimaryOfficer() {
		UUID caseId = insertCase("RC-XFER-REJ", CATEGORY_CYBER, InternalCaseStatus.VERIFYING, 1);
		authenticate("officer.demo");

		UUID routingRequestId = initiateInvestigationHandoffHandler.handle(
				new InitiateInvestigationHandoffCommand(caseId, UNIT_PA05, "Chuyển sang PA05", 1));

		authenticate("investigator.p12.cyber");
		rejectCaseRoutingRequestHandler.handle(
				new RejectCaseRoutingRequestCommand(routingRequestId, "Không thuộc phạm vi"));

		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.VERIFYING.name());
		assertThat(loadPrimaryOfficerId(caseId)).isEqualTo(OFFICER_DEMO_ID);
		assertThat(loadHandlingUnitId(caseId)).isEqualTo(WARD_UNIT_ID);
	}

	@Test
	void acceptRejectedWhenNoOnDutyInvestigatorAtTargetUnit() {
		UUID caseId = insertCase("RC-XFER-NOINV", CATEGORY_CYBER, InternalCaseStatus.VERIFYING, 1);
		authenticate("officer.demo");

		jdbc.update(
				"UPDATE duty_shifts SET ends_at = ? WHERE unit_id = ?",
				Timestamp.from(Instant.parse("2020-01-01T00:00:00Z")),
				UNIT_PA05);

		UUID routingRequestId = initiateInvestigationHandoffHandler.handle(
				new InitiateInvestigationHandoffCommand(caseId, UNIT_PA05, "Chuyển sang PA05", 1));

		authenticate("investigator.p12.cyber");
		assertThatThrownBy(() -> acceptCaseRoutingRequestHandler.handle(new AcceptCaseRoutingRequestCommand(routingRequestId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.anyMatch(err -> "no_on_duty_investigator".equals(err.code())));
	}

	@Test
	void officerListsWardAndProvincialTargetsForCyberCase() {
		UUID caseId = insertCase("RC-XFER-LIST", CATEGORY_CYBER, InternalCaseStatus.VERIFYING, 1);
		authenticate("officer.demo");

		var units = investigationTargetUnitsHandler.handle(caseId);

		assertThat(units).hasSize(2);
		assertThat(units.get(0).scope()).isEqualTo(InvestigationTargetScope.WARD_GENERAL);
		assertThat(units.get(1).code()).isEqualTo("UNIT-PA05");
		assertThat(units.get(1).scope()).isEqualTo(InvestigationTargetScope.PROVINCE_SPECIALIZED);
	}

	@Test
	void socialOrderCaseListsWardInvestigationOfficeOnly() {
		UUID caseId = insertCase("RC-XFER-SO", CATEGORY_SOCIAL_ORDER, InternalCaseStatus.VERIFYING, 1);
		authenticate("officer.demo");

		var units = investigationTargetUnitsHandler.handle(caseId);

		assertThat(units).extracting(u -> u.code()).containsExactly("UNIT-INV-W7948");
	}

	@Test
	void unassignedOfficerCannotInitiateHandoff() {
		UUID caseId = insertCase("RC-XFER-403", CATEGORY_CYBER, InternalCaseStatus.VERIFYING, 1);
		authenticate("officer.demo2");

		assertThatThrownBy(() -> initiateInvestigationHandoffHandler.handle(
				new InitiateInvestigationHandoffCommand(caseId, UNIT_PA05, "Transfer", 1)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.FORBIDDEN.value()));
	}

	@Test
	void handoffRejectedWhenTargetNotAllowed() {
		UUID caseId = insertCase("RC-XFER-BADUNIT", CATEGORY_CYBER, InternalCaseStatus.VERIFYING, 1);
		authenticate("officer.demo");

		assertThatThrownBy(() -> initiateInvestigationHandoffHandler.handle(
				new InitiateInvestigationHandoffCommand(caseId, PROVINCE_UNIT_ID, "Transfer", 1)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.anyMatch(err -> "not_allowed".equals(err.code())));
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private UUID insertCase(String caseCode, UUID categoryId, InternalCaseStatus status, int version) {
		UUID caseId = UUID.randomUUID();
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    handling_unit_id, receiving_unit_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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
				WARD_UNIT_ID,
				WARD_UNIT_ID,
				version,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, OFFICER_DEMO_ID);
		return caseId;
	}

	private String loadCaseStatus(UUID caseId) {
		return jdbc.queryForObject("SELECT status FROM report_cases WHERE id = ?", String.class, caseId);
	}

	private UUID loadHandlingUnitId(UUID caseId) {
		return jdbc.queryForObject(
				"SELECT handling_unit_id FROM report_cases WHERE id = ?", UUID.class, caseId);
	}

	private UUID loadPrimaryOfficerId(UUID caseId) {
		return jdbc.query(
				"""
				SELECT user_id
				FROM case_assignments
				WHERE case_id = ? AND assignment_role = 'PRIMARY' AND removed_at IS NULL
				""",
				rs -> rs.next() ? rs.getObject("user_id", UUID.class) : null,
				caseId);
	}

	private UUID loadReceivingUnitId(UUID caseId) {
		return jdbc.queryForObject(
				"SELECT receiving_unit_id FROM report_cases WHERE id = ?", UUID.class, caseId);
	}

	private String loadRoutingType(UUID routingRequestId) {
		return jdbc.queryForObject(
				"SELECT routing_type FROM case_routing_requests WHERE id = ?",
				String.class,
				routingRequestId);
	}

	private Long eventCount(UUID caseId, String eventType) {
		return jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = ?",
				Long.class,
				caseId,
				eventType);
	}

	private boolean primaryAssignmentExists(UUID caseId, UUID userId) {
		Long count = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_assignments
				WHERE case_id = ? AND user_id = ? AND assignment_role = 'PRIMARY' AND removed_at IS NULL
				""",
				Long.class,
				caseId,
				userId);
		return count != null && count > 0;
	}
}
