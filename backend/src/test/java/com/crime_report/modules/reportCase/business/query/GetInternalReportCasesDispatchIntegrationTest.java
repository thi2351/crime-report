package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.InternalReportCaseListFilterValidator;
import com.crime_report.modules.reportCase.service.UnitQueueRouter;
import com.crime_report.testsupport.DispatchRoutingTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * E2E submit → route → unit queue list; assignedToMe excludes unclaimed cases.
 */
@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:report_case_test_internal_list_dispatch;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class GetInternalReportCasesDispatchIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final String DISPATCH_LIST_CASE_DESCRIPTION = "Dispatch to list integration test case";

	@MockitoBean
	EvidenceStorageService storageService;

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private UnitQueueRouter unitQueueRouter;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private InternalReportCaseListFilterValidator filterValidator;

	@Autowired
	private GetInternalReportCasesQueryHandler listHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void resetDispatchListCases() {
		jdbc.update("DELETE FROM case_dispatch_audits");
		jdbc.update("""
				DELETE FROM citizen_case_links WHERE case_id IN (
				    SELECT id FROM report_cases WHERE description = ?
				)
				""", DISPATCH_LIST_CASE_DESCRIPTION);
		jdbc.update("DELETE FROM report_cases WHERE description = ?", DISPATCH_LIST_CASE_DESCRIPTION);
	}

	@Test
	void routedCaseVisibleInUnitQueueButNotAssignedToMe() {
		UUID caseId = DispatchRoutingTestFixtures.submitCaseForWard7948(
				registerHandler,
				submitHandler,
				jwtDecoder,
				jwtAuthenticationConverter,
				jwtTokenService,
				"dispatch.list.queue",
				DISPATCH_LIST_CASE_DESCRIPTION);
		unitQueueRouter.routeOnCitizenSubmit(caseId);

		authenticateOfficer();

		var unitQueueQuery = filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, null, null, true, null);
		var unitQueuePage = listHandler.handle(unitQueueQuery);

		assertThat(unitQueuePage.content())
				.anySatisfy(row -> {
					assertThat(row.id()).isEqualTo(caseId);
					assertThat(row.status()).isEqualTo(InternalCaseStatus.NEW.name());
					assertThat(row.primaryOfficerId()).isNull();
					assertThat(row.handlingUnitId()).isEqualTo(UNIT_W7948);
				});

		var assignedQuery = filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, true, null, null, null);
		var assignedPage = listHandler.handle(assignedQuery);

		assertThat(assignedPage.content()).noneMatch(row -> row.id().equals(caseId));
	}

	private void authenticateOfficer() {
		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}
}
