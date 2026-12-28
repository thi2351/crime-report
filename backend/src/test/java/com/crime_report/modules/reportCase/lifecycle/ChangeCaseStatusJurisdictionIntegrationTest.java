package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChangeCaseStatusJurisdictionIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private ChangeCaseStatusHandler changeCaseStatusHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void provinceCommanderCannotChangeStatusOnOutOfProvinceCase() {
		authenticate("commander.province.demo");

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(caseId, "RC-STATUS-OUT", "11", "267", now);

		var command = new ChangeCaseStatusCommand(
				caseId, InternalCaseStatus.VERIFYING, "Start verification", 1, null, null);

		assertThatThrownBy(() -> changeCaseStatusHandler.handle(command))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.NOT_FOUND.value()));
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private void insertReportCase(UUID caseId, String caseCode, String provinceCode, String wardCode, Instant reportedAt) {
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text, incident_location,
				    version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ST_SetSRID(ST_MakePoint(106.7, 10.8), 4326)::geography, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				"Change status jurisdiction test",
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt),
				InternalCaseStatus.NEW.name(),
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
