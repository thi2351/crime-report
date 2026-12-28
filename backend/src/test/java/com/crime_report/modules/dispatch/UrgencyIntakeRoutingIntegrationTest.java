package com.crime_report.modules.dispatch;

import com.crime_report.testsupport.UrgencyTestFixtures;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.UnitQueueRouter;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.QueuedCaseTestFixtures;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:report_case_test_urgency_routing;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class UrgencyIntakeRoutingIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_P12 = UUID.fromString("f0000001-0000-4000-8000-000000000002");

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
	void resetCases() {
		jdbc.update("DELETE FROM case_events");
		jdbc.update("DELETE FROM case_dispatch_audits");
		jdbc.update("""
				DELETE FROM citizen_case_links WHERE case_id IN (
				    SELECT id FROM report_cases WHERE description LIKE 'Urgency routing test%'
				)
				""");
		jdbc.update("DELETE FROM report_cases WHERE description LIKE 'Urgency routing test%'");
	}

	@Test
	void criticalHappeningNowRoutesToProvincialUnit() {
		UUID caseId = submitCase("urgency.provincial", true, true, false);

		var row = loadCaseRow(caseId);
		assertThat(row.unitId()).isEqualTo(UNIT_P12);
		assertThat(row.urgencyLevel()).isEqualTo("CRITICAL");

		String reason = jdbc.queryForObject(
				"SELECT reason FROM case_dispatch_audits WHERE case_id = ? ORDER BY created_at DESC LIMIT 1",
				String.class,
				caseId);
		assertThat(reason).isEqualTo(DispatchAuditReason.URGENCY_PROVINCIAL_ESCALATION.name());
		assertThat(jdbc.queryForObject(
				"SELECT COUNT(open_case_count) FROM case_dispatch_audits WHERE case_id = ?",
				Long.class,
				caseId)).isZero();
	}

	@Test
	void lowUrgencyStillRoutesToWardUnit() {
		UUID caseId = submitCase("urgency.ward", false, false, false);

		var row = loadCaseRow(caseId);
		assertThat(row.unitId()).isEqualTo(UNIT_W7948);
		assertThat(jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_dispatch_audits WHERE case_id = ?",
				Long.class,
				caseId)).isZero();
	}

	@Test
	void criticalWithoutHappeningNowRoutesToWard() {
		UUID caseId = submitCase("urgency.critical.ward", true, false, true);

		var row = loadCaseRow(caseId);
		assertThat(row.urgencyLevel()).isEqualTo("CRITICAL");
		assertThat(row.unitId()).isEqualTo(UNIT_W7948);
		assertThat(jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_dispatch_audits WHERE case_id = ?",
				Long.class,
				caseId)).isZero();
	}

	@Test
	void legacyColumnFallbackEscalatesWhenJsonEmpty() {
		UUID caseId = insertLegacyCriticalCaseWithHappeningNowColumnOnly();

		unitQueueRouter.routeOnCitizenSubmit(caseId);

		var row = loadCaseRow(caseId);
		assertThat(row.unitId()).isEqualTo(UNIT_P12);

		String reason = jdbc.queryForObject(
				"SELECT reason FROM case_dispatch_audits WHERE case_id = ? ORDER BY created_at DESC LIMIT 1",
				String.class,
				caseId);
		assertThat(reason).isEqualTo(DispatchAuditReason.URGENCY_PROVINCIAL_ESCALATION.name());
	}

	private UUID insertLegacyCriticalCaseWithHappeningNowColumnOnly() {
		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-06-27T08:00:00Z");
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at,
				    status, has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status, urgency_answers,
				    province_code, ward_code, address_text,
				    handling_unit_id, primary_officer_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				"URG-LEGACY-" + caseId.toString().substring(0, 8),
				QueuedCaseTestFixtures.DEFAULT_CATEGORY_ID,
				"Urgency routing test legacy fallback",
				Timestamp.from(now),
				Timestamp.from(now),
				InternalCaseStatus.NEW.name(),
				false,
				true,
				false,
				85,
				"CRITICAL",
				"Preliminary",
				null,
				"12",
				"7948",
				"Test address",
				null,
				null,
				1,
				Timestamp.from(now),
				Timestamp.from(now));
		return caseId;
	}

	private UUID submitCase(String username, boolean weapon, boolean happening, boolean injured) {
		UUID userId = registerAndAuthenticate(username, username + "@test.local");
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Urgency routing test case",
				null,
				10.7720,
				106.6979,
				"12",
				"7948",
				"Test address",
				UrgencyTestFixtures.answers(weapon, happening, injured),
				List.of(),
				true,
				subjectLookupKey));
		unitQueueRouter.routeOnCitizenSubmit(result.caseId());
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
				SELECT handling_unit_id, urgency_level
				FROM report_cases WHERE id = ?
				""",
				(rs, rowNum) -> new CaseRow(
						rs.getObject("handling_unit_id", UUID.class),
						rs.getString("urgency_level")),
				caseId);
	}

	private record CaseRow(UUID unitId, String urgencyLevel) {
	}
}
