package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.lifecycle.CitizenCaseLinkJdbcRepository;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.PublicCaseStatus;
import com.crime_report.testsupport.TestSecurityContext;
import com.crime_report.shared.pagination.PageRequest;
import com.crime_report.shared.pagination.SortDirection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import com.crime_report.shared.exception.ValidatorException;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class GetCitizenReportCasesIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");

	private static final String INSERT_REPORT_CASE =
			"INSERT INTO report_cases (id, case_code, category_id, description, occurred_at, " +
			"reported_at, status, " +
			"urgency_score, urgency_level, urgency_status, province_code, ward_code, " +
			"address_text, incident_location, version, created_at, updated_at) " +
			"VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ST_SetSRID(ST_MakePoint(106.7, 10.8), 4326)::geography, ?, ?, ?)";

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private GetCitizenReportCasesQueryHandler listHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private CitizenCaseLinkJdbcRepository citizenCaseLinkRepository;

	// ── AC1: returns own cases with all required summary fields ────────────────

	@Test
	void listReturnsOwnCasesWithSummaryFields() {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"list01.own", "list01.own@demo.local"));
		String lookupKey = "stub-subject:" + userIdFrom(registered.accessToken());
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);

		UUID caseId1 = UUID.randomUUID();
		UUID caseId2 = UUID.randomUUID();
		Instant now = Instant.now();
		insertCase(caseId1, "RC-LIST01-001", InternalCaseStatus.NEW, now);
		insertCase(caseId2, "RC-LIST01-002", InternalCaseStatus.VERIFYING, now.minusSeconds(60));
		citizenCaseLinkRepository.insert(lookupKey, caseId1, now);
		citizenCaseLinkRepository.insert(lookupKey, caseId2, now.minusSeconds(60));

		var page = listHandler.handle(new GetCitizenReportCasesQuery(
				PageRequest.of(0, 20), SortDirection.DESC, null));

		assertThat(page.content()).hasSize(2);
		page.content().forEach(item -> {
			assertThat(item.caseCode()).isNotBlank();
			assertThat(item.publicStatus()).isNotNull();
			assertThat(item.categoryCode()).isNotBlank();
			assertThat(item.categoryName()).isNotBlank();
			assertThat(item.reportedAt()).isNotNull();
			assertThat(item.evidenceSummary()).isNotNull();
		});
	}

	// ── AC2: another citizen's cases are not returned ──────────────────────────

	@Test
	void listDoesNotReturnOtherCitizensCases() {
		var citizenA = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"list02.a", "list02.a@demo.local"));
		var citizenB = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"list02.b", "list02.b@demo.local"));
		String lookupKeyB = "stub-subject:" + userIdFrom(citizenB.accessToken());

		UUID caseIdB = UUID.randomUUID();
		Instant now = Instant.now();
		insertCase(caseIdB, "RC-LIST02-B01", InternalCaseStatus.NEW, now);
		citizenCaseLinkRepository.insert(lookupKeyB, caseIdB, now);

		// Authenticate as citizen A (no linked cases)
		TestSecurityContext.setJwt(jwtDecoder.decode(citizenA.accessToken()), jwtAuthenticationConverter);

		var page = listHandler.handle(new GetCitizenReportCasesQuery(
				PageRequest.of(0, 20), SortDirection.DESC, null));

		assertThat(page.content()).isEmpty();
		assertThat(page.totalElements()).isZero();
	}

	// ── AC3: publicStatus filter returns only matching cases ──────────────────

	@Test
	void listFiltersOnPublicStatus() {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"list03.filter", "list03.filter@demo.local"));
		String lookupKey = "stub-subject:" + userIdFrom(registered.accessToken());
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);

		Instant now = Instant.now();
		UUID caseReceived = UUID.randomUUID();
		UUID caseUnderReview = UUID.randomUUID();
		insertCase(caseReceived, "RC-LIST03-001", InternalCaseStatus.NEW, now);
		insertCase(caseUnderReview, "RC-LIST03-002", InternalCaseStatus.VERIFYING, now.minusSeconds(30));
		citizenCaseLinkRepository.insert(lookupKey, caseReceived, now);
		citizenCaseLinkRepository.insert(lookupKey, caseUnderReview, now.minusSeconds(30));

		var page = listHandler.handle(new GetCitizenReportCasesQuery(
				PageRequest.of(0, 20), SortDirection.DESC, PublicCaseStatus.UNDER_REVIEW));

		assertThat(page.totalElements()).isEqualTo(1);
		assertThat(page.content()).hasSize(1);
		assertThat(page.content().get(0).publicStatus()).isEqualTo(PublicCaseStatus.UNDER_REVIEW);
	}

	// ── AC4: empty result when citizen has no linked cases ────────────────────

	@Test
	void listReturnsEmptyWhenNoCases() {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"list04.empty", "list04.empty@demo.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);

		var page = listHandler.handle(new GetCitizenReportCasesQuery(
				PageRequest.of(0, 20), SortDirection.DESC, null));

		assertThat(page.content()).isEmpty();
		assertThat(page.totalElements()).isZero();
	}

	// ── AC5: unauthenticated caller is rejected ────────────────────────────────

	@Test
	void listWithoutAuthenticationThrows() {
		// SecurityContextClearExtension already cleared the context — no JWT set
		assertThatThrownBy(() -> listHandler.handle(new GetCitizenReportCasesQuery(
				PageRequest.of(0, 20), SortDirection.DESC, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
	}

	// ── helpers ───────────────────────────────────────────────────────────────

	private UUID userIdFrom(String accessToken) {
		return UUID.fromString(jwtDecoder.decode(accessToken).getSubject());
	}

	private void insertCase(UUID caseId, String caseCode, InternalCaseStatus status, Instant reportedAt) {
		jdbc.update(
				INSERT_REPORT_CASE,
				caseId,
				caseCode,
				CATEGORY_ID,
				"Test description for list integration test",
				Timestamp.from(reportedAt.minusSeconds(3600)),
				Timestamp.from(reportedAt),
				status.name(),
				50,
				"MEDIUM",
				"Preliminary",
				"12",
				"7948",
				"123 Test Street",
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
	}
}
