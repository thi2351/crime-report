package com.crime_report.modules.dispatch.controller;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import org.junit.jupiter.api.AfterEach;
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

class ListDutyShiftsHttpIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");

	@Autowired
	private WebApplicationContext webApplicationContext;

	@Autowired
	private LoginHandler loginHandler;

	private MockMvc mockMvc;

	@BeforeEach
	void setUpMockMvc() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();
	}

	@Test
	void unauthenticatedListReturns401() throws Exception {
		mockMvc.perform(get("/api/internal/duty-shifts").param("unitId", UNIT_W7948.toString()))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void unitAliasRouteReturnsRoster() throws Exception {
		String token = loginToken("officer.demo");
		mockMvc.perform(get("/api/internal/units/{unitId}/duty-shifts", UNIT_W7948)
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isArray())
				.andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)));
	}

	private String loginToken(String username) {
		return loginHandler.handle(new LoginCommand(username, "Password123!")).accessToken();
	}
}
