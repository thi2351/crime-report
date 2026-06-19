package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.InternalReportCaseListFilterValidator;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class GetInternalReportCasesIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");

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

	@Test
	void officerSeesOnlyCasesWithinAbacJurisdiction() {
		authenticateOfficer();

		UUID inScopeCaseId = UUID.randomUUID();
		UUID outOfScopeCaseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(inScopeCaseId, "RC-IN-SCOPE", "12", "7948", now);
		insertReportCase(outOfScopeCaseId, "RC-OUT-SCOPE", "11", "267", now);

		var query = filterValidator.validateAndBuild(0, 20, "desc", null, null, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-IN-SCOPE");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-OUT-SCOPE");
	}

	@Test
	void invalidCategoryReturns400() {
		authenticateOfficer();

		assertThatThrownBy(() -> filterValidator.validateAndBuild(
				0, 20, "desc", null, null, "NOT_A_CATEGORY", null, null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void wardCommanderSeesOnlyCasesWithinAbacJurisdiction() {
		authenticate("commander.ward.demo");

		UUID inScopeCaseId = UUID.randomUUID();
		UUID outOfScopeCaseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(inScopeCaseId, "RC-DIST-IN", "12", "7948", now);
		insertReportCase(outOfScopeCaseId, "RC-DIST-OUT", "11", "267", now);

		var query = filterValidator.validateAndBuild(0, 20, "desc", null, null, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-DIST-IN");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-DIST-OUT");
	}

	@Test
	void provinceCommanderSeesAllWardsInProvinceButNotOtherProvinces() {
		authenticate("commander.province.demo");

		UUID ward7948 = UUID.randomUUID();
		UUID ward2572 = UUID.randomUUID();
		UUID otherProvince = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(ward7948, "RC-PROV-LIST-7948", "12", "7948", now);
		insertReportCase(ward2572, "RC-PROV-LIST-2572", "12", "2572", now);
		insertReportCase(otherProvince, "RC-PROV-LIST-OUT", "11", "267", now);

		var query = filterValidator.validateAndBuild(0, 20, "desc", null, null, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-PROV-LIST-7948", "RC-PROV-LIST-2572");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-PROV-LIST-OUT");
	}

	@Test
	void nationalCommanderSeesCasesAcrossProvinces() {
		authenticate("commander.national.demo");

		UUID province12 = UUID.randomUUID();
		UUID province11 = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(province12, "RC-NAT-12", "12", "7948", now);
		insertReportCase(province11, "RC-NAT-11", "11", "267", now);

		var query = filterValidator.validateAndBuild(0, 20, "desc", null, null, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-NAT-12", "RC-NAT-11");
	}

	private void authenticateOfficer() {
		authenticate("officer.demo");
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private void insertReportCase(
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
				"Internal queue test case",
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
}
