package com.crime_report.modules.reportCase.activity;

import com.crime_report.modules.reportCase.routing.AcceptCaseRoutingRequestCommand;
import com.crime_report.modules.reportCase.routing.AcceptCaseRoutingRequestHandler;
import com.crime_report.modules.reportCase.routing.InitiateCaseRoutingRequestCommand;
import com.crime_report.modules.reportCase.routing.InitiateCaseRoutingRequestHandler;
import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.lifecycle.ClaimCaseHandler;
import com.crime_report.modules.reportCase.lifecycle.ClaimCaseCommand;
import com.crime_report.modules.reportCase.lifecycle.GetInternalReportCaseDetailQueryHandler;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.QueuedCaseTestFixtures;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Story 10.9 — activity event persistence and internal timeline API shape.
 */
@IntegrationTest
class ActivityEventsIntegrationTest {

	private static final UUID OFFICER_7948 = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W524 = UUID.fromString("f0000001-0000-4000-8000-000000000005");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private ClaimCaseHandler claimHandler;

	@Autowired
	private InitiateCaseRoutingRequestHandler initiateHandler;

	@Autowired
	private AcceptCaseRoutingRequestHandler acceptHandler;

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
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-ACT-%'
				)
				""");
		jdbc.update("""
				DELETE FROM case_events WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-ACT-%'
				)
				""");
		jdbc.update("DELETE FROM case_routing_requests");
		jdbc.update("""
				DELETE FROM report_cases WHERE case_code LIKE 'RC-ACT-%'
				""");
	}

	@Test
	void claimRecordsCaseClaimedOnTimeline() {
		UUID caseId = QueuedCaseTestFixtures.insertQueuedCase(
				jdbc, "RC-ACT-CLAIM", UNIT_W7948, UNIT_W7948, "7948", null, "Activity claim test");
		authenticate("officer.demo");

		claimHandler.handle(new ClaimCaseCommand(caseId));
		var detail = detailHandler.handle(caseId);

		assertThat(eventCount(caseId, "CASE_CLAIMED")).isEqualTo(1L);
		assertThat(detail.activityLog()).anySatisfy(entry -> {
			assertThat(entry.eventType()).isEqualTo("CASE_CLAIMED");
			assertThat(entry.title()).isNotBlank();
			assertThat(entry.description()).contains("nhận xử lý");
		});
	}

	@Test
	void routingAcceptRecordsUnitTransferredOnTimeline() {
		UUID caseId = QueuedCaseTestFixtures.insertQueuedCase(
				jdbc, "RC-ACT-TRANSFER", UNIT_W7948, UNIT_W7948, "7948", null, "Activity transfer test");
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, OFFICER_7948);
		jdbc.update(
				"UPDATE report_cases SET status = ? WHERE id = ?",
				InternalCaseStatus.VERIFYING.name(),
				caseId);

		authenticate("officer.demo");
		UUID routingRequestId = initiateHandler.handle(new InitiateCaseRoutingRequestCommand(
				caseId, UNIT_W524, "Wrong ward", 1));

		authenticate("officer.ward524");
		acceptHandler.handle(new AcceptCaseRoutingRequestCommand(routingRequestId));

		authenticate("officer.demo");
		var detail = detailHandler.handle(caseId);

		assertThat(eventCount(caseId, "UNIT_TRANSFERRED")).isEqualTo(1L);
		assertThat(detail.activityLog()).anySatisfy(entry -> {
			assertThat(entry.eventType()).isEqualTo("UNIT_TRANSFERRED");
			assertThat(entry.title()).isEqualTo("Chuyển đơn vị tiếp nhận");
			assertThat(entry.details()).isNotEmpty();
		});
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
}
