package com.crime_report.modules.dispatch;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.modules.reportCase.service.UnitQueueRouter;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:report_case_test_dispatch;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class AutoDispatchIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");

	@MockitoBean
	EvidenceStorageService storageService;

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private UnitQueueRouter unitQueueRouter;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void resetDispatchIntegrationCases() {
		jdbc.update("DELETE FROM case_events");
		jdbc.update("DELETE FROM case_dispatch_audits");
		jdbc.update("""
				DELETE FROM citizen_case_links WHERE case_id IN (
				    SELECT id FROM report_cases
				    WHERE description IN ('Auto-dispatch integration test case', 'seed case')
				)
				""");
		jdbc.update("""
				DELETE FROM report_cases
				WHERE description IN ('Auto-dispatch integration test case', 'seed case')
				""");
	}

	@Test
	void submitRoutesCaseToW7948UnitQueue() {
		UUID caseId = submitCase("dispatch.happy", "SOCIAL_ORDER", "12", "7948");

		unitQueueRouter.routeOnCitizenSubmit(caseId);

		var row = loadCaseRow(caseId);
		assertThat(row.officerId()).isNull();
		assertThat(row.unitId()).isEqualTo(UNIT_W7948);
		assertThat(row.receivingUnitId()).isEqualTo(UNIT_W7948);
		assertThat(row.autoAssigned()).isFalse();
		assertThat(row.status()).isEqualTo("NEW");

		assertThat(eventCount(caseId, "CASE_QUEUED")).isEqualTo(1L);
		assertThat(eventCount(caseId, "OFFICER_ASSIGNED")).isZero();
	}

	@Test
	void wardWithoutGeneralPoliceUnitRecordsNoWardUnitAudit() {
		UUID caseId = submitCase("dispatch.noward", "SOCIAL_ORDER", "11", "267");

		unitQueueRouter.routeOnCitizenSubmit(caseId);

		var row = loadCaseRow(caseId);
		assertThat(row.officerId()).isNull();
		assertThat(row.unitId()).isNull();
		assertThat(row.receivingUnitId()).isNull();

		String reason = jdbc.queryForObject(
				"SELECT reason FROM case_dispatch_audits WHERE case_id = ?",
				String.class,
				caseId);
		assertThat(reason).isEqualTo(DispatchAuditReason.NO_WARD_UNIT.name());
		assertThat(eventCount(caseId, "CASE_QUEUED")).isZero();
	}

	@Test
	void redispatchIsIdempotent() {
		UUID caseId = submitCase("dispatch.idempotent", "SOCIAL_ORDER", "12", "7948");
		unitQueueRouter.routeOnCitizenSubmit(caseId);

		unitQueueRouter.routeOnCitizenSubmit(caseId);

		var row = loadCaseRow(caseId);
		assertThat(row.unitId()).isEqualTo(UNIT_W7948);
		assertThat(row.officerId()).isNull();
		assertThat(eventCount(caseId, "CASE_QUEUED")).isEqualTo(1L);
		assertThat(jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_dispatch_audits WHERE case_id = ?",
				Long.class,
				caseId)).isZero();
	}

	@Test
	void cyberCategoryStillRoutesToWardUnitQueue() {
		UUID caseId = submitCase("dispatch.cyber", "CYBER", "12", "7948");

		unitQueueRouter.routeOnCitizenSubmit(caseId);

		var row = loadCaseRow(caseId);
		assertThat(row.officerId()).isNull();
		assertThat(row.unitId()).isEqualTo(UNIT_W7948);
		assertThat(eventCount(caseId, "CASE_QUEUED")).isEqualTo(1L);
	}

	private UUID submitCase(String username, String categoryCode, String provinceCode, String wardCode) {
		UUID userId = registerAndAuthenticate(username, username + "@test.local");
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				categoryCode,
				"Auto-dispatch integration test case",
				null,
				10.7720,
				106.6979,
				provinceCode,
				wardCode,
				"Test address",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				subjectLookupKey));
		return result.caseId();
	}

	private UUID registerAndAuthenticate(String username, String email) {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(username, email));
		var jwt = jwtDecoder.decode(registered.accessToken());
		TestSecurityContext.setJwt(jwt, jwtAuthenticationConverter);
		return jwtTokenService.fromJwt(jwt).id();
	}

	private CaseRow loadCaseRow(UUID caseId) {
		return jdbc.queryForObject(
				"""
				SELECT primary_officer_id, handling_unit_id, receiving_unit_id, auto_assigned, status
				FROM report_cases WHERE id = ?
				""",
				(rs, rowNum) -> new CaseRow(
						rs.getObject("primary_officer_id", UUID.class),
						rs.getObject("handling_unit_id", UUID.class),
						rs.getObject("receiving_unit_id", UUID.class),
						rs.getBoolean("auto_assigned"),
						rs.getString("status")),
				caseId);
	}

	private long eventCount(UUID caseId, String eventType) {
		Long count = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = ?",
				Long.class,
				caseId,
				eventType);
		return count == null ? 0 : count;
	}

	private record CaseRow(
			UUID officerId,
			UUID unitId,
			UUID receivingUnitId,
			boolean autoAssigned,
			String status) {
	}
}
