package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.UnitQueueSql;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseListFilterValidator;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.QueuedCaseTestFixtures;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:report_case_unit_queue_list;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class GetInternalReportCasesUnitQueueIntegrationTest {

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
	void unitQueueSqlFragmentDoesNotGlueJdbcParameters() {
		String whereTail = " AND rc.status = ?";
		assertThat(whereTail + UnitQueueSql.UNASSIGNED_AT_HANDLING_UNIT_LIST).doesNotContain("?AND");
	}

	@Test
	void unitQueueReturnsOnlyUnassignedCasesAtOfficerUnit() {
		authenticate("officer.demo");
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");

		QueuedCaseTestFixtures.insertUnitQueueCase(
				jdbc, "RC-UQ-QUEUED", InternalCaseStatus.NEW, UNIT_W7948, null, 50, reportedAt, TEST_DESCRIPTION);
		QueuedCaseTestFixtures.insertUnitQueueCase(
				jdbc, "RC-UQ-ASSIGNED", InternalCaseStatus.NEW, UNIT_W7948, OFFICER_DEMO_ID, 50, reportedAt, TEST_DESCRIPTION);

		var query = filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, null, null, true, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-UQ-QUEUED");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-UQ-ASSIGNED");
	}

	@Test
	void verificationPhaseExcludesTransferredToInvestigation() {
		authenticate("officer.demo");
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");

		QueuedCaseTestFixtures.insertUnitQueueCase(
				jdbc, "RC-UQ-NEW", InternalCaseStatus.NEW, UNIT_W7948, null, 50, reportedAt, TEST_DESCRIPTION);
		QueuedCaseTestFixtures.insertUnitQueueCase(
				jdbc,
				"RC-UQ-XFER",
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				UNIT_W7948,
				null,
				50,
				reportedAt,
				TEST_DESCRIPTION);

		var query = filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, null, null, true, "VERIFICATION");
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-UQ-NEW");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-UQ-XFER");
	}

	@Test
	void investigationPhaseReturnsTransferredUnassignedAtInvestigatorUnit() {
		authenticate("investigator.p12.cyber");
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");

		QueuedCaseTestFixtures.insertUnitQueueCase(
				jdbc,
				"RC-UQ-INV",
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				UNIT_PA05_CYBER,
				null,
				50,
				reportedAt,
				TEST_DESCRIPTION);

		var query = filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, null, null, true, "INVESTIGATION");
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-UQ-INV");
	}

	@Test
	void unitQueueSortsByUrgencyDescThenReportedAtAsc() {
		authenticate("officer.demo");
		Instant earlier = Instant.parse("2026-04-01T09:00:00Z");
		Instant later = Instant.parse("2026-04-01T11:00:00Z");

		QueuedCaseTestFixtures.insertUnitQueueCase(
				jdbc, "RC-UQ-LOW", InternalCaseStatus.NEW, UNIT_W7948, null, 10, later, TEST_DESCRIPTION);
		QueuedCaseTestFixtures.insertUnitQueueCase(
				jdbc, "RC-UQ-HIGH", InternalCaseStatus.NEW, UNIT_W7948, null, 90, earlier, TEST_DESCRIPTION);

		var query = filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, null, null, true, null);
		var page = listHandler.handle(query);

		List<String> codes = page.content().stream()
				.filter(row -> row.caseCode().startsWith("RC-UQ-"))
				.map(r -> r.caseCode())
				.toList();
		assertThat(codes.indexOf("RC-UQ-HIGH")).isLessThan(codes.indexOf("RC-UQ-LOW"));
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}
}
