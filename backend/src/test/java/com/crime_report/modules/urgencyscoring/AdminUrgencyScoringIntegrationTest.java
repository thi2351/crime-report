package com.crime_report.modules.urgencyscoring;

import com.crime_report.testsupport.UrgencyTestFixtures;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.modules.urgencyscoring.business.command.CreateUrgencyCriterionHandler;
import com.crime_report.modules.urgencyscoring.business.command.UpdateUrgencyCriterionHandler;
import com.crime_report.modules.urgencyscoring.business.query.GetCitizenUrgencyCriteriaQueryHandler;
import com.crime_report.modules.urgencyscoring.webModels.CreateUrgencyCriterionRequest;
import com.crime_report.modules.urgencyscoring.webModels.UpdateUrgencyCriterionRequest;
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
		"spring.datasource.url=jdbc:h2:mem:report_case_test_urgency_admin;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class AdminUrgencyScoringIntegrationTest {

	@MockitoBean
	EvidenceStorageService storageService;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private UpdateUrgencyCriterionHandler updateCriterionHandler;

	@Autowired
	private CreateUrgencyCriterionHandler createCriterionHandler;

	@Autowired
	private GetCitizenUrgencyCriteriaQueryHandler citizenCriteriaHandler;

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
		jdbc.update("""
				DELETE FROM citizen_case_links WHERE case_id IN (
				    SELECT id FROM report_cases WHERE description LIKE 'Urgency scoring admin test%'
				)
				""");
		jdbc.update("DELETE FROM report_cases WHERE description LIKE 'Urgency scoring admin test%'");
	}

	@Test
	void updatedWeaponWeightReflectedOnSubmit() {
		loginAsAdmin();
		updateCriterionHandler.handle("HAS_WEAPON", new UpdateUrgencyCriterionRequest(null, null, 50, null, null));

		UUID caseId = submitSocialOrderWithWeapon();

		Integer score = jdbc.queryForObject(
				"SELECT urgency_score FROM report_cases WHERE id = ?",
				Integer.class,
				caseId);
		// SOCIAL_ORDER base 15 + weapon 50 = 65
		assertThat(score).isEqualTo(65);
	}

	@Test
	void newCriterionEnabledForAllCategoriesOnCreate() {
		loginAsAdmin();
		createCriterionHandler.handle(new CreateUrgencyCriterionRequest(
				"NEAR_SCHOOL",
				"Gần trường",
				"Vụ việc xảy ra gần trường học không?",
				10,
				4,
				true));

		var citizenLogin = loginHandler.handle(new LoginCommand("citizen.demo", "Password123!"));
		TestSecurityContext.setJwt(
				jwtDecoder.decode(citizenLogin.accessToken()), jwtAuthenticationConverter);

		var criteria = citizenCriteriaHandler.handle("SOCIAL_ORDER");
		assertThat(criteria).extracting(c -> c.code()).contains("NEAR_SCHOOL");
	}

	private void loginAsAdmin() {
		var login = loginHandler.handle(new LoginCommand("admin.demo", "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private UUID submitSocialOrderWithWeapon() {
		var registered = registerHandler.handle(
				CitizenTestFixtures.registerCommand("urgency.admin", "urgency.admin@test.local"));
		var jwt = jwtDecoder.decode(registered.accessToken());
		TestSecurityContext.setJwt(jwt, jwtAuthenticationConverter);
		UUID userId = jwtTokenService.fromJwt(jwt).id();
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Urgency scoring admin test",
				null,
				10.7720,
				106.6979,
				"12",
				"7948",
				"Test address",
				UrgencyTestFixtures.answers(true, false, false),
				List.of(),
				true,
				subjectLookupKey));
		return result.caseId();
	}
}
