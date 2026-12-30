package com.crime_report.modules.caselocking.controller;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.testsupport.QueuedCaseTestFixtures;
import com.crime_report.testsupport.TestCaseCleanup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CaseLockHttpIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID OFFICER_A = UUID.fromString("b0000001-0000-4000-8000-000000000012");
	private static final UUID OFFICER_B = UUID.fromString("b0000001-0000-4000-8000-000000000013");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");

	@Autowired
	private WebApplicationContext webApplicationContext;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private JdbcTemplate jdbc;

	private MockMvc mockMvc;

	@BeforeEach
	void setUpMockMvc() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();
		TestCaseCleanup.deleteCasesWhere(jdbc, "case_code LIKE 'RC-LOCK-%'");
	}

	@AfterEach
	void cleanInsertedCases() {
		TestCaseCleanup.deleteCasesWhere(jdbc, "case_code LIKE 'RC-LOCK-%'");
	}

	@Test
	void acquireReturnsTokenAndSecondAcquireReturns423() throws Exception {
		UUID caseId = insertViewableCase("ACQUIRE");
		String tokenA = loginToken("investigator.demo3");

		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.acquired").value(true))
				.andExpect(jsonPath("$.lockToken", notNullValue()))
				.andExpect(jsonPath("$.lockedByOfficerId").value(OFFICER_A.toString()));

		String tokenB = loginToken("investigator.demo4");
		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + tokenB))
				.andExpect(status().isLocked())
				.andExpect(jsonPath("$.acquired").value(false))
				.andExpect(jsonPath("$.lockedByOfficerId").value(OFFICER_A.toString()));
	}

	@Test
	void acquireUnknownCaseReturns404() throws Exception {
		UUID unknownCaseId = UUID.randomUUID();
		String token = loginToken("investigator.demo3");

		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", unknownCaseId)
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.errors[0].code").value("not_found"));
	}

	@Test
	void getStatusReturnsLockWithoutToken() throws Exception {
		UUID caseId = insertViewableCase("STATUS");
		String token = loginToken("investigator.demo3");

		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lockedByOfficerId").value(OFFICER_A.toString()))
				.andExpect(jsonPath("$.lockedAt", notNullValue()))
				.andExpect(jsonPath("$.expiresAt", notNullValue()));
	}

	@Test
	void citizenWithoutPermissionGets403() throws Exception {
		UUID caseId = insertViewableCase("CITIZEN");
		String token = loginToken("citizen.demo");

		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());
	}

	@Test
	void heartbeatAndReleaseLifecycle() throws Exception {
		UUID caseId = insertViewableCase("LIFECYCLE");
		String auth = loginToken("investigator.demo3");

		String body = mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + auth))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();

		String lockToken = body.replaceAll("(?s).*\"lockToken\"\\s*:\\s*\"([^\"]+)\".*", "$1");

		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock/heartbeat", caseId)
						.header("Authorization", "Bearer " + auth)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"lockToken\":\"" + lockToken + "\"}"))
				.andExpect(status().isOk());

		mockMvc.perform(delete("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + auth)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"lockToken\":\"" + lockToken + "\"}"))
				.andExpect(status().isOk());

		String tokenB = loginToken("investigator.demo4");
		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + tokenB))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lockedByOfficerId").value(OFFICER_B.toString()));
	}

	@Test
	void wrongTokenReleaseLeavesLock() throws Exception {
		UUID caseId = insertViewableCase("WRONG-TOKEN");
		String auth = loginToken("investigator.demo3");

		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + auth))
				.andExpect(status().isOk());

		mockMvc.perform(delete("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + auth)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"lockToken\":\"wrong-token\"}"))
				.andExpect(status().isBadRequest());

		String tokenB = loginToken("investigator.demo4");
		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + tokenB))
				.andExpect(status().isLocked());
	}

	@Test
	void officerIdInBodyCannotTakeOverAnotherOfficersLock() throws Exception {
		UUID caseId = insertViewableCase("TAKEOVER");
		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + loginToken("investigator.demo3")))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + loginToken("investigator.demo4"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"officerId\":\"" + OFFICER_A + "\"}"))
				.andExpect(status().isLocked())
				.andExpect(jsonPath("$.lockedByOfficerId").value(OFFICER_A.toString()));
	}

	@Test
	void beaconReleasesOnlyWithTheRightToken() throws Exception {
		UUID caseId = insertViewableCase("BEACON");
		String body = mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock", caseId)
						.header("Authorization", "Bearer " + loginToken("investigator.demo3")))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String lockToken = body.replaceAll("(?s).*\"lockToken\"\\s*:\\s*\"([^\"]+)\".*", "$1");

		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock/release-beacon", caseId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"officerId\":\"" + OFFICER_A + "\",\"lockToken\":\"wrong-token\"}"))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/internal/report-cases/{caseId}/lock/release-beacon", caseId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"officerId\":\"" + OFFICER_A + "\",\"lockToken\":\"" + lockToken + "\"}"))
				.andExpect(status().isOk());
	}

	private UUID insertViewableCase(String suffix) {
		return QueuedCaseTestFixtures.insertQueuedCase(
				jdbc, "RC-LOCK-" + suffix, UNIT_W7948, UNIT_W7948, "7948");
	}

	private String loginToken(String username) {
		return loginHandler.handle(new LoginCommand(username, "Password123!")).accessToken();
	}
}
