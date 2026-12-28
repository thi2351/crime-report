package com.crime_report.modules.reportCase.category;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseHandler;
import com.crime_report.testsupport.UrgencyTestFixtures;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.category.ListAdminCrimeCategoriesQueryHandler;
import com.crime_report.modules.reportCase.category.CategoryChangeAuditEntity;
import com.crime_report.modules.reportCase.category.CategoryChangeAuditJpaRepository;
import com.crime_report.modules.reportCase.category.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.category.AdminCategoryResponse;
import com.crime_report.modules.urgencyscoring.business.query.GetCitizenUrgencyCriteriaQueryHandler;
import com.crime_report.modules.urgencyscoring.webmodels.CitizenUrgencyCriterionResponse;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminCategoryCrudIntegrationTest extends AbstractPostgresIntegrationTest {

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private CreateCrimeCategoryHandler createHandler;

	@Autowired
	private UpdateCrimeCategoryHandler updateHandler;

	@Autowired
	private DeactivateCrimeCategoryHandler deactivateHandler;

	@Autowired
	private ListAdminCrimeCategoriesQueryHandler listHandler;

	@Autowired
	private CategoryChangeAuditJpaRepository auditRepository;

	@Autowired
	private CrimeCategoryJpaRepository categoryRepository;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private GetCitizenUrgencyCriteriaQueryHandler citizenCriteriaHandler;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private WebApplicationContext webApplicationContext;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();
	}

	private void loginAsAdmin() {
		var login = loginHandler.handle(new LoginCommand("admin.demo", "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	@Test
	void adminCanCreateListUpdateAndSeeAuditTrail() {
		loginAsAdmin();

		var created = createHandler.handle(new CreateCrimeCategoryCommand(
				"VIOLENCE_TEST", "Violence", "Physical violence", "HIGH", null, "POLICE", true, null));

		assertThat(created.code()).isEqualTo("VIOLENCE_TEST");
		assertThat(created.id()).isNotNull();
		assertThat(created.active()).isTrue();

		List<AdminCategoryResponse> list = listHandler.handle();
		assertThat(list).extracting(AdminCategoryResponse::code).contains("VIOLENCE_TEST");

		var updated = updateHandler.handle(new UpdateCrimeCategoryCommand(
				created.id(), "Violence Updated", null, null, null, null, null, null));
		assertThat(updated.name()).isEqualTo("Violence Updated");

		var audits = auditRepository.findByCategoryId(created.id());
		assertThat(audits).hasSizeGreaterThanOrEqualTo(2);
		assertThat(audits).extracting(CategoryChangeAuditEntity::getOperation)
				.contains("CREATE", "UPDATE");
	}

	@Test
	void deactivateSetsInactiveFlagAndDeletedAt() {
		loginAsAdmin();

		var created = createHandler.handle(new CreateCrimeCategoryCommand(
				"FRAUD_TEST", "Fraud", null, "MEDIUM", null, "POLICE", true, null));

		deactivateHandler.handle(new DeactivateCrimeCategoryCommand(created.id()));

		var entity = categoryRepository.findById(created.id()).orElseThrow();
		assertThat(entity.isActive()).isFalse();
		assertThat(entity.getDeletedAt()).isNotNull();

		var audits = auditRepository.findByCategoryId(created.id());
		assertThat(audits).extracting(CategoryChangeAuditEntity::getOperation)
				.contains("DEACTIVATE");
	}

	@Test
	void officerCannotListAdminCategories() throws Exception {
		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));

		mockMvc.perform(get("/api/internal/admin/categories")
						.header("Authorization", "Bearer " + login.accessToken()))
				.andExpect(status().isForbidden());
	}

	@Test
	void unauthenticatedCannotAccessAdminCategories() throws Exception {
		mockMvc.perform(get("/api/internal/admin/categories"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void updateCategoryCriterionMappingReflectedForCitizen() {
		loginAsAdmin();

		var created = createHandler.handle(new CreateCrimeCategoryCommand(
				"MAPPING_TEST", "Mapping Test", null, "MEDIUM", null, "POLICE", true,
				List.of("HAS_WEAPON", "IS_HAPPENING_NOW", "HAS_INJURED_PEOPLE")));

		updateHandler.handle(new UpdateCrimeCategoryCommand(
				created.id(), null, null, null, null, null, null,
				List.of("HAS_WEAPON", "IS_HAPPENING_NOW")));

		var citizenLogin = loginHandler.handle(new LoginCommand("citizen.demo", "Password123!"));
		TestSecurityContext.setJwt(
				jwtDecoder.decode(citizenLogin.accessToken()), jwtAuthenticationConverter);

		List<CitizenUrgencyCriterionResponse> criteria = citizenCriteriaHandler.handle("MAPPING_TEST");
		assertThat(criteria).extracting(CitizenUrgencyCriterionResponse::code)
				.containsExactlyInAnyOrder("HAS_WEAPON", "IS_HAPPENING_NOW");
	}

	@Test
	void deactivatedCategoryRejectedOnSubmit() {
		jdbc.update(
				"INSERT INTO crime_categories (id, code, name, description, default_urgency_level, default_department_type, is_active, deleted_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
				UUID.fromString("e0000001-0000-4000-8000-000000000099"),
				"DEACTIVATED_TEST", "Deactivated", null, "LOW", "POLICE", false,
				java.sql.Timestamp.from(Instant.now()),
				java.sql.Timestamp.from(Instant.now()),
				java.sql.Timestamp.from(Instant.now()));

		var citizenLogin = loginHandler.handle(new LoginCommand("citizen.demo", "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(citizenLogin.accessToken()), jwtAuthenticationConverter);

		var command = new SubmitReportCaseCommand("DEACTIVATED_TEST", "Test description",
				null, 10.0, 106.0, "12", "7948", "Test address",
				UrgencyTestFixtures.noAnswers(),
				List.of(), true, null);

		assertThatThrownBy(() -> submitHandler.handle(command))
				.isInstanceOf(ValidatorException.class)
				.satisfies(e -> assertThat(((ValidatorException) e).getErrors())
						.anySatisfy(err -> assertThat(err.code()).isEqualTo("unknown")));
	}

	@Test
	void duplicateCodeRejectedOnCreate() {
		loginAsAdmin();

		createHandler.handle(new CreateCrimeCategoryCommand(
				"DUPLICATE_CODE", "Original", null, "LOW", null, "POLICE", true, null));

		assertThatThrownBy(() -> createHandler.handle(new CreateCrimeCategoryCommand(
				"DUPLICATE_CODE", "Duplicate", null, "LOW", null, "POLICE", true, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(e -> assertThat(((ValidatorException) e).getErrors())
						.anySatisfy(err -> assertThat(err.code()).isEqualTo("duplicate")));
	}

	@Test
	void invalidUrgencyLevelRejectedOnCreate() {
		loginAsAdmin();

		assertThatThrownBy(() -> createHandler.handle(new CreateCrimeCategoryCommand(
				"VALID_CODE", "Valid", null, "EXTREME", null, "POLICE", true, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(e -> assertThat(((ValidatorException) e).getErrors())
						.anySatisfy(err -> assertThat(err.field()).isEqualTo("urgencyLevel")));
	}

	@Test
	void updateNonExistentCategoryReturns404() {
		loginAsAdmin();

		assertThatThrownBy(() -> updateHandler.handle(new UpdateCrimeCategoryCommand(
				UUID.randomUUID(), "Name", null, null, null, null, null, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(e -> assertThat(((ValidatorException) e).getHttpCode().value()).isEqualTo(404));
	}
}
