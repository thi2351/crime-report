package com.crime_report.modules.reportCase.lifecycle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.testsupport.AbstractPostgresIntegrationTest;
import com.crime_report.testsupport.CaseStaffTestFixtures;

class ChangeCaseStatusVersionConflictIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID OFFICER_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID WARD_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000001");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private WebApplicationContext webApplicationContext;

	private MockMvc mockMvc;
	private String officerToken;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();
		officerToken = loginHandler.handle(new LoginCommand("officer.demo", "Password123!")).accessToken();
	}

	@Test
	void staleVersionIsRefusedAndDoesNotChangeStatus() throws Exception {
		UUID caseId = insertVerifyingCase();

		mockMvc.perform(patch("/api/internal/report-cases/" + caseId + "/status")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"toStatus\":\"VERIFYING\",\"version\":0,\"reason\":\"stale save\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].code").value("version_conflict"));

		String status = jdbc.queryForObject(
				"SELECT status FROM report_cases WHERE id = ?",
				String.class,
				caseId);
		Integer version = jdbc.queryForObject(
				"SELECT version FROM report_cases WHERE id = ?",
				Integer.class,
				caseId);
		assertThat(status).isEqualTo(InternalCaseStatus.VERIFYING.name());
		assertThat(version).isEqualTo(1);
	}

	private UUID insertVerifyingCase() {
		UUID caseId = UUID.randomUUID();
		Instant now = Instant.now();
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text, incident_location,
				    handling_unit_id, receiving_unit_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ST_SetSRID(ST_MakePoint(106.7, 10.8), 4326)::geography, ?, ?, ?, ?, ?)
				""",
				caseId,
				"RC-VERSION-" + caseId.toString().substring(0, 8),
				CATEGORY_ID,
				"Version conflict test",
				Timestamp.from(now),
				Timestamp.from(now),
				InternalCaseStatus.VERIFYING.name(),
				50,
				"MEDIUM",
				"Preliminary",
				"12",
				"7948",
				"123 Demo Street",
				WARD_UNIT_ID,
				WARD_UNIT_ID,
				1,
				Timestamp.from(now),
				Timestamp.from(now));
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, OFFICER_DEMO_ID);
		return caseId;
	}
}
