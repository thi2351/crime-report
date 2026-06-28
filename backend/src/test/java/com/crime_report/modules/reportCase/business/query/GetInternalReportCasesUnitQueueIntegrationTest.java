package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.InternalReportCaseListFilterValidator;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:report_case_unit_queue_list;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class GetInternalReportCasesUnitQueueIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_PA05_CYBER = UUID.fromString("f0000001-0000-4000-8000-000000000006");
	private static final UUID OFFICER_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final String TEST_DESCRIPTION = "Unit queue list filter integration test";

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private InternalReportCaseListFilterValidator filterValidator;

	@Autowired
	private GetInternalReportCasesQueryHandler listHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@AfterEach
	void cleanupTestCases() {
		jdbc.update("DELETE FROM report_cases WHERE description = ?", TEST_DESCRIPTION);
	}

	@Test
	void unitQueueReturnsOnlyUnassignedCasesAtOfficerUnit() {
		authenticate("officer.demo");
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");

		UUID queuedId = UUID.randomUUID();
		UUID assignedId = UUID.randomUUID();
		insertUnitQueueCase(
				queuedId, "RC-UQ-QUEUED", InternalCaseStatus.NEW, UNIT_W7948, null, 50, reportedAt);
		insertUnitQueueCase(
				assignedId, "RC-UQ-ASSIGNED", InternalCaseStatus.NEW, UNIT_W7948, OFFICER_DEMO_ID, 50, reportedAt);

		var query = filterValidator.validateAndBuild(
				0, 20, "desc", null, null, null, null, null, null, null, null, null, true, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-UQ-QUEUED");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-UQ-ASSIGNED");
	}

	@Test
	void verificationPhaseExcludesTransferredToInvestigation() {
		authenticate("officer.demo");
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");

		UUID newQueuedId = UUID.randomUUID();
		UUID transferredQueuedId = UUID.randomUUID();
		insertUnitQueueCase(
				newQueuedId, "RC-UQ-NEW", InternalCaseStatus.NEW, UNIT_W7948, null, 50, reportedAt);
		insertUnitQueueCase(
				transferredQueuedId,
				"RC-UQ-XFER",
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				UNIT_W7948,
				null,
				50,
				reportedAt);

		var query = filterValidator.validateAndBuild(
				0, 20, "desc", null, null, null, null, null, null, null, null, null, true, "VERIFICATION");
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-UQ-NEW");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-UQ-XFER");
	}

	@Test
	void investigationPhaseReturnsTransferredUnassignedAtInvestigatorUnit() {
		authenticate("investigator.p12.cyber");
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");

		UUID investigationQueuedId = UUID.randomUUID();
		insertUnitQueueCase(
				investigationQueuedId,
				"RC-UQ-INV",
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				UNIT_PA05_CYBER,
				null,
				50,
				reportedAt);

		var query = filterValidator.validateAndBuild(
				0, 20, "desc", null, null, null, null, null, null, null, null, null, true, "INVESTIGATION");
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-UQ-INV");
	}

	@Test
	void unitQueueSortsByUrgencyDescThenReportedAtAsc() {
		authenticate("officer.demo");
		Instant earlier = Instant.parse("2026-04-01T09:00:00Z");
		Instant later = Instant.parse("2026-04-01T11:00:00Z");

		insertUnitQueueCase(
				UUID.randomUUID(), "RC-UQ-LOW", InternalCaseStatus.NEW, UNIT_W7948, null, 10, later);
		insertUnitQueueCase(
				UUID.randomUUID(), "RC-UQ-HIGH", InternalCaseStatus.NEW, UNIT_W7948, null, 90, earlier);

		var query = filterValidator.validateAndBuild(
				0, 20, "desc", null, null, null, null, null, null, null, null, null, true, null);
		var page = listHandler.handle(query);

		List<String> codes = page.content().stream()
				.filter(row -> row.caseCode().startsWith("RC-UQ-"))
				.map(r -> r.caseCode())
				.toList();
		assertThat(codes.indexOf("RC-UQ-HIGH")).isLessThan(codes.indexOf("RC-UQ-LOW"));
	}

	@Test
	void wardListWithoutUnitQueueUnchanged() {
		authenticate("officer.demo");
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");

		UUID inScopeId = UUID.randomUUID();
		UUID outOfScopeId = UUID.randomUUID();
		insertUnitQueueCase(
				inScopeId, "RC-UQ-IN", InternalCaseStatus.NEW, UNIT_W7948, null, 50, reportedAt);
		insertReportCaseWithoutUnit(outOfScopeId, "RC-UQ-OUT", "11", "267", reportedAt);

		var query = filterValidator.validateAndBuild(
				0, 20, "desc", null, null, null, null, null, null, null, null, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-UQ-IN");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-UQ-OUT");
	}

	private void insertUnitQueueCase(
			UUID caseId,
			String caseCode,
			InternalCaseStatus status,
			UUID handlingUnitId,
			UUID primaryOfficerId,
			int urgencyScore,
			Instant reportedAt) {
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    handling_unit_id, primary_officer_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				TEST_DESCRIPTION,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt),
				status.name(),
				false,
				false,
				false,
				urgencyScore,
				"MEDIUM",
				"Preliminary",
				"12",
				"7948",
				"Test address",
				handlingUnitId,
				primaryOfficerId,
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
	}

	private void insertReportCaseWithoutUnit(
			UUID caseId, String caseCode, String provinceCode, String wardCode, Instant reportedAt) {
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				TEST_DESCRIPTION,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt),
				InternalCaseStatus.NEW.name(),
				false,
				false,
				false,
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

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}
}
