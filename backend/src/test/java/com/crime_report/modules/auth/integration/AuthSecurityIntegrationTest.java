package com.crime_report.modules.auth.integration;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthSecurityIntegrationTest extends AbstractPostgresIntegrationTest {

	@Autowired
	private WebApplicationContext webApplicationContext;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private RegisterCitizenHandler registerHandler;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();
	}

	@Test
	void unauthenticatedInternalRequestReturns401() throws Exception {
		mockMvc.perform(get("/api/internal/report-cases"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void citizenTokenOnInternalRouteReturns403() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"security.citizen.test", "security.citizen@test.local"));

		mockMvc.perform(get("/api/internal/report-cases")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isForbidden());
	}

	@Test
	void officerTokenOnInternalRouteReturns200() throws Exception {
		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));

		mockMvc.perform(get("/api/internal/report-cases")
						.header("Authorization", "Bearer " + login.accessToken()))
				.andExpect(status().isOk());
	}

	@Test
	void unauthenticatedInternalDetailRequestReturns401() throws Exception {
		mockMvc.perform(get("/api/internal/report-cases/" + UUID.randomUUID()))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void citizenTokenOnInternalDetailRouteReturns403() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"security.citizen.detail", "security.citizen.detail@test.local"));

		mockMvc.perform(get("/api/internal/report-cases/" + UUID.randomUUID())
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isForbidden());
	}

	@Test
	void meEndpointReturnsScopeAndPermissionsForInternalUser() throws Exception {
		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));

		mockMvc.perform(get("/api/auth/me")
						.header("Authorization", "Bearer " + login.accessToken()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("officer.demo"))
				.andExpect(jsonPath("$.accountType").value("internal"))
				.andExpect(jsonPath("$.roles[0]").value("DUTY_OFFICER"))
				.andExpect(jsonPath("$.permissions").isArray())
				.andExpect(jsonPath("$.scopeLevel").value("WARD"))
				.andExpect(jsonPath("$.jurisdictionIds").isArray());
	}
}
