package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.InternalReportCaseListFilterValidator;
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

/**
 * Unit queue submit path — queued cases are visible in ward list but not in assignedToMe until claimed.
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
	void queuedCaseVisibleInWardListButNotAssignedToMe() {
		UUID caseId = submitCaseForWard7948("dispatch.list.queue");
		unitQueueRouter.routeOnCitizenSubmit(caseId);

		authenticateOfficer();

		var wardQuery = filterValidator.validateAndBuild(
				0, 20, "desc", null, null, null, null, null, null, null, null, null, null, null);
		var wardPage = listHandler.handle(wardQuery);

		assertThat(wardPage.content())
				.anySatisfy(row -> {
					assertThat(row.id()).isEqualTo(caseId);
					assertThat(row.status()).isEqualTo(InternalCaseStatus.NEW.name());
					assertThat(row.primaryOfficerId()).isNull();
					assertThat(row.handlingUnitId()).isEqualTo(UNIT_W7948);
				});

		var assignedQuery = filterValidator.validateAndBuild(
				0, 20, "desc", null, null, null, null, null, null, null, true, null, null, null);
		var assignedPage = listHandler.handle(assignedQuery);

		assertThat(assignedPage.content()).noneMatch(row -> row.id().equals(caseId));
	}

	private UUID submitCaseForWard7948(String username) {
		UUID userId = registerAndAuthenticateCitizen(username, username + "@test.local");
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				DISPATCH_LIST_CASE_DESCRIPTION,
				null,
				10.7720,
				106.6979,
				"12",
				"7948",
				"Test address",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				subjectLookupKey));
		return result.caseId();
	}

	private UUID registerAndAuthenticateCitizen(String username, String email) {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(username, email));
		var jwt = jwtDecoder.decode(registered.accessToken());
		TestSecurityContext.setJwt(jwt, jwtAuthenticationConverter);
		return jwtTokenService.fromJwt(jwt).id();
	}

	private void authenticateOfficer() {
		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}
}
