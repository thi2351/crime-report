package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.reportCase.business.query.GetInternalReportCaseDetailQueryHandler;
import com.crime_report.modules.reportCase.business.query.GetRoutingTargetUnitsQueryHandler;
import com.crime_report.modules.reportCase.business.query.ListPendingRoutingRequestsQueryHandler;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.RoutingRequestStatus;
import com.crime_report.modules.reportCase.domain.RoutingType;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class CaseRoutingRequestIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID OFFICER_7948 = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID OFFICER_524 = UUID.fromString("b0000001-0000-4000-8000-00000000000a");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W524 = UUID.fromString("f0000001-0000-4000-8000-000000000005");
	private static final UUID UNIT_P12 = UUID.fromString("f0000001-0000-4000-8000-000000000002");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private InitiateCaseRoutingRequestHandler initiateHandler;

	@Autowired
	private AcceptCaseRoutingRequestHandler acceptHandler;

	@Autowired
	private RejectCaseRoutingRequestHandler rejectHandler;

	@Autowired
	private ListPendingRoutingRequestsQueryHandler listPendingHandler;

	@Autowired
	private GetInternalReportCaseDetailQueryHandler detailHandler;

	@Autowired
	private GetRoutingTargetUnitsQueryHandler routingTargetUnitsHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void cleanRoutingData() {
		jdbc.update("""
				DELETE FROM case_assignments WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-ROUTE-%'
				)
				""");
		jdbc.update("DELETE FROM case_routing_requests");
		jdbc.update("DELETE FROM case_dispatch_audits");
		jdbc.update("""
				DELETE FROM report_cases WHERE case_code LIKE 'RC-ROUTE-%'
				""");
		ensureWard524DutyShift();
	}

	private void ensureWard524DutyShift() {
		Long count = jdbc.queryForObject(
				"SELECT COUNT(*) FROM duty_shifts WHERE id = ?",
				Long.class,
				UUID.fromString("e0000001-0000-4000-8000-000000000008"));
		if (count != null && count > 0) {
			return;
		}
		jdbc.update(
				"""
				INSERT INTO duty_shifts (
				    id, user_id, unit_id, role_on_duty, province_code, ward_code,
				    starts_at, ends_at, created_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
				""",
				UUID.fromString("e0000001-0000-4000-8000-000000000008"),
				OFFICER_524,
				UNIT_W524,
				"DUTY_OFFICER",
				"12",
				"524",
				Timestamp.from(Instant.parse("2026-01-01T00:00:00Z")),
				Timestamp.from(Instant.parse("2027-01-01T00:00:00Z")));
	}

	@Test
	void transferAcceptQueuesAtTargetUnit() {
		UUID caseId = insertVerifyingCase("RC-ROUTE-ACCEPT", OFFICER_7948, "12", "7948", 1);
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, OFFICER_7948);
		assertThat(activeAssignmentCount(caseId)).isGreaterThan(0L);
		authenticate("officer.demo");

		UUID routingRequestId = initiateHandler.handle(new InitiateCaseRoutingRequestCommand(
				caseId, UNIT_W524, "Wrong ward reported", 1));

		assertThat(loadRoutingType(routingRequestId)).isEqualTo(RoutingType.TRANSFER.name());
		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.WAITING_FOR_TRANSFER.name());
		assertThat(loadOfficerId(caseId)).isEqualTo(OFFICER_7948);

		Long routingEvents = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_events
				WHERE case_id = ? AND event_type IN ('ROUTING_REQUESTED', 'STATUS_CHANGED')
				""",
				Long.class,
				caseId);
		assertThat(routingEvents).isGreaterThanOrEqualTo(2L);

		authenticate("officer.ward524");
		acceptHandler.handle(new AcceptCaseRoutingRequestCommand(routingRequestId));

		assertThat(loadWardCode(caseId)).isEqualTo("524");
		assertThat(loadAssignedUnitId(caseId)).isEqualTo(UNIT_W524);
		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.VERIFYING.name());
		assertThat(loadOfficerId(caseId)).isNull();
		assertThat(activeAssignmentCount(caseId)).isZero();
		assertThat(eventCount(caseId, "CASE_QUEUED")).isEqualTo(1L);
		assertThat(eventCount(caseId, "UNIT_TRANSFERRED")).isEqualTo(1L);
		assertUnitTransferredPayload(
				caseId,
				UNIT_W7948,
				UNIT_W524,
				UNIT_W7948,
				"Wrong ward reported");
		assertThat(auditExists(caseId, DispatchAuditReason.TRANSFER_ACCEPTED.name())).isTrue();

		authenticate("officer.demo");
		var detail = detailHandler.handle(caseId);
		assertThat(detail.activityLog()).anySatisfy(entry ->
				assertThat(entry.eventType()).isEqualTo("UNIT_TRANSFERRED"));
		assertThatCode(() -> detailHandler.handle(caseId)).doesNotThrowAnyException();
	}

	@Test
	void transferRejectRestoresProducerWardDispatch() {
		UUID caseId = insertVerifyingCase("RC-ROUTE-REJECT", OFFICER_7948, "12", "7948", 1);
		authenticate("officer.demo");

		UUID routingRequestId = initiateHandler.handle(new InitiateCaseRoutingRequestCommand(
				caseId, UNIT_W524, "Try reroute", 1));

		authenticate("officer.ward524");
		rejectHandler.handle(new RejectCaseRoutingRequestCommand(routingRequestId, "Not our ward"));

		assertThat(loadWardCode(caseId)).isEqualTo("7948");
		assertThat(loadAssignedUnitId(caseId)).isEqualTo(UNIT_W7948);
		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.VERIFYING.name());
		assertThat(loadOfficerId(caseId)).isNull();
		assertThat(eventCount(caseId, "CASE_QUEUED")).isEqualTo(1L);
		assertThat(auditExists(caseId, DispatchAuditReason.TRANSFER_REJECTED.name())).isTrue();

		authenticate("officer.demo");
		assertThat(detailHandler.handle(caseId).caseCode()).isEqualTo("RC-ROUTE-REJECT");
	}

	@Test
	void escalateAcceptQueuesAtProvincialUnit() {
		UUID caseId = insertVerifyingCase("RC-ROUTE-PROV", OFFICER_7948, "12", "7948", 1);
		authenticate("officer.demo");

		UUID routingRequestId = initiateHandler.handle(new InitiateCaseRoutingRequestCommand(
				caseId, UNIT_P12, "Escalate to province", 1));

		assertThat(loadRoutingType(routingRequestId)).isEqualTo(RoutingType.ESCALATE.name());

		authenticate("commander.province.demo");
		var inbox = listPendingHandler.handle(RoutingRequestStatus.PENDING);
		assertThat(inbox).extracting(r -> r.routingType()).contains(RoutingType.ESCALATE);

		acceptHandler.handle(new AcceptCaseRoutingRequestCommand(routingRequestId));

		assertThat(loadAssignedUnitId(caseId)).isEqualTo(UNIT_P12);
		assertThat(loadOfficerId(caseId)).isNull();
		assertThat(eventCount(caseId, "CASE_QUEUED")).isEqualTo(1L);
		assertThat(eventCount(caseId, "UNIT_TRANSFERRED")).isEqualTo(1L);
		assertThat(auditExists(caseId, DispatchAuditReason.ESCALATE_ACCEPTED.name())).isTrue();
	}

	@Test
	void initiateRecordsAuditAndBlocksDuplicatePending() {
		UUID caseId = insertVerifyingCase("RC-ROUTE-DUP", OFFICER_7948, "12", "7948", 1);
		authenticate("officer.demo");

		initiateHandler.handle(new InitiateCaseRoutingRequestCommand(caseId, UNIT_W524, "First", 1));

		assertThat(auditExists(caseId, DispatchAuditReason.OFFICER_INITIATED_REROUTE.name())).isTrue();

		assertThatThrownBy(() -> initiateHandler.handle(new InitiateCaseRoutingRequestCommand(
				caseId, UNIT_W524, "Second", 2)))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void producerCanViewCaseWhilePending() {
		UUID caseId = insertVerifyingCase("RC-ROUTE-LIST", OFFICER_7948, "12", "7948", 1);
		authenticate("officer.demo");

		initiateHandler.handle(new InitiateCaseRoutingRequestCommand(caseId, UNIT_W524, "Pending list", 1));

		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.WAITING_FOR_TRANSFER.name());
		assertThat(loadOfficerId(caseId)).isEqualTo(OFFICER_7948);
		assertThat(detailHandler.handle(caseId).caseCode()).isEqualTo("RC-ROUTE-LIST");

		Long visible = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_assignments ca
				WHERE ca.case_id = ?
				  AND ca.user_id = ?
				  AND ca.assignment_role = 'PRIMARY'
				  AND ca.removed_at IS NULL
				""",
				Long.class,
				caseId,
				OFFICER_7948);
		assertThat(visible).isEqualTo(1L);
	}

	@Test
	void investigationCaseCanEscalateButNotTransfer() {
		UUID caseId = UUID.randomUUID();
		UUID investigatorId = UUID.fromString("b0000001-0000-4000-8000-000000000003");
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
				"RC-ROUTE-INV",
				CATEGORY_ID,
				"Investigation escalate",
				Timestamp.from(now),
				Timestamp.from(now),
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name(),
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				"12",
				"7948",
				"Test",
				UNIT_W7948,
				UNIT_W7948,
				false,
				1,
				Timestamp.from(now),
				Timestamp.from(now));
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, investigatorId);

		authenticate("investigator.demo");

		assertThatThrownBy(() -> initiateHandler.handle(new InitiateCaseRoutingRequestCommand(
				caseId, UNIT_W524, "Ward transfer not allowed", 1)))
				.isInstanceOf(ValidatorException.class);

		UUID routingRequestId = initiateHandler.handle(new InitiateCaseRoutingRequestCommand(
				caseId, UNIT_P12, "Escalate during investigation", 1));

		assertThat(loadRoutingType(routingRequestId)).isEqualTo(RoutingType.ESCALATE.name());
	}

	@Test
	void investigationEscalateAcceptQueuesAtProvincialUnit() {
		UUID caseId = UUID.randomUUID();
		UUID investigatorId = UUID.fromString("b0000001-0000-4000-8000-000000000003");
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
				"RC-ROUTE-INV-ACCEPT",
				CATEGORY_ID,
				"Investigation escalate accept",
				Timestamp.from(now),
				Timestamp.from(now),
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name(),
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				"12",
				"7948",
				"Test",
				UNIT_W7948,
				UNIT_W7948,
				false,
				1,
				Timestamp.from(now),
				Timestamp.from(now));
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, investigatorId);

		authenticate("investigator.demo");

		UUID routingRequestId = initiateHandler.handle(new InitiateCaseRoutingRequestCommand(
				caseId, UNIT_P12, "Escalate investigation to province", 1));

		authenticate("commander.province.demo");
		acceptHandler.handle(new AcceptCaseRoutingRequestCommand(routingRequestId));

		assertThat(loadAssignedUnitId(caseId)).isEqualTo(UNIT_P12);
		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name());
		assertThat(loadOfficerId(caseId)).isNull();
		assertThat(eventCount(caseId, "CASE_QUEUED")).isEqualTo(1L);
		assertThat(auditExists(caseId, DispatchAuditReason.ESCALATE_ACCEPTED.name())).isTrue();
	}

	@Test
	void commanderInitiatesTransferInJurisdiction() {
		UUID caseId = insertVerifyingCase("RC-ROUTE-CMD", OFFICER_7948, "12", "7948", 1);
		authenticate("commander.ward.demo");

		var targets = routingTargetUnitsHandler.handle(caseId);
		assertThat(targets.targets()).isNotEmpty();

		UUID routingRequestId = initiateHandler.handle(new InitiateCaseRoutingRequestCommand(
				caseId, UNIT_W524, "Commander reroute wrong ward", 1));

		assertThat(loadRoutingType(routingRequestId)).isEqualTo(RoutingType.TRANSFER.name());
		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.WAITING_FOR_TRANSFER.name());

		authenticate("officer.ward524");
		acceptHandler.handle(new AcceptCaseRoutingRequestCommand(routingRequestId));

		assertThat(loadAssignedUnitId(caseId)).isEqualTo(UNIT_W524);
		assertThat(loadOfficerId(caseId)).isNull();
		assertThat(activeAssignmentCount(caseId)).isZero();
	}

	@Test
	void commanderOutsideWardCannotInitiateTransfer() {
		UUID caseId = insertVerifyingCase("RC-ROUTE-CMD-JURIS", OFFICER_524, "12", "524", 1);
		authenticate("commander.ward.demo");

		assertThatThrownBy(() -> initiateHandler.handle(new InitiateCaseRoutingRequestCommand(
				caseId, UNIT_W7948, "Out of jurisdiction", 1)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	private UUID insertVerifyingCase(
			String caseCode, UUID officerId, String province, String ward, int version) {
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
				"Routing test case",
				Timestamp.from(now),
				Timestamp.from(now),
				InternalCaseStatus.VERIFYING.name(),
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				province,
				ward,
				"Test",
				ward.equals("7948") ? UNIT_W7948 : UNIT_W524,
				ward.equals("7948") ? UNIT_W7948 : UNIT_W524,
				false,
				version,
				Timestamp.from(now),
				Timestamp.from(now));
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, officerId);
		return caseId;
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private String loadRoutingType(UUID routingRequestId) {
		return jdbc.queryForObject(
				"SELECT routing_type FROM case_routing_requests WHERE id = ?", String.class, routingRequestId);
	}

	private String loadWardCode(UUID caseId) {
		return jdbc.queryForObject("SELECT ward_code FROM report_cases WHERE id = ?", String.class, caseId);
	}

	private UUID loadAssignedUnitId(UUID caseId) {
		return jdbc.queryForObject(
				"SELECT handling_unit_id FROM report_cases WHERE id = ?", UUID.class, caseId);
	}

	private UUID loadOfficerId(UUID caseId) {
		var ids = jdbc.query(
				"""
				SELECT user_id
				FROM case_assignments
				WHERE case_id = ? AND assignment_role = 'PRIMARY' AND removed_at IS NULL
				""",
				(rs, rowNum) -> rs.getObject("user_id", UUID.class),
				caseId);
		return ids.isEmpty() ? null : ids.get(0);
	}

	private String loadCaseStatus(UUID caseId) {
		return jdbc.queryForObject("SELECT status FROM report_cases WHERE id = ?", String.class, caseId);
	}

	private boolean auditExists(UUID caseId, String reason) {
		Long count = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_dispatch_audits WHERE case_id = ? AND reason = ?",
				Long.class,
				caseId,
				reason);
		return count != null && count > 0;
	}

	private Long eventCount(UUID caseId, String eventType) {
		return jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = ?",
				Long.class,
				caseId,
				eventType);
	}

	private void assertUnitTransferredPayload(
			UUID caseId,
			UUID sourceUnitId,
			UUID targetUnitId,
			UUID receivingUnitId,
			String reason) {
		String payloadJson = jdbc.queryForObject(
				"""
				SELECT payload FROM case_events
				WHERE case_id = ? AND event_type = 'UNIT_TRANSFERRED'
				LIMIT 1
				""",
				String.class,
				caseId);
		assertThat(payloadJson).contains("\"sourceUnitId\":\"" + sourceUnitId + "\"");
		assertThat(payloadJson).contains("\"targetUnitId\":\"" + targetUnitId + "\"");
		assertThat(payloadJson).contains("\"receivingUnitId\":\"" + receivingUnitId + "\"");
		assertThat(payloadJson).contains("\"approvedByUserId\":");
		assertThat(payloadJson).contains("\"reason\":\"" + reason + "\"");
	}

	private Long activeAssignmentCount(UUID caseId) {
		return jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_assignments WHERE case_id = ? AND removed_at IS NULL",
				Long.class,
				caseId);
	}
}
