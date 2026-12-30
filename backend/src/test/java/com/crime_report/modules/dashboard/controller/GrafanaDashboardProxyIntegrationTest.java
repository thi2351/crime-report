package com.crime_report.modules.dashboard.controller;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GrafanaDashboardProxyIntegrationTest extends AbstractPostgresIntegrationTest {

	private static HttpServer grafanaStub;
	private static int grafanaPort;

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

	@AfterAll
	static void stopGrafanaStub() {
		if (grafanaStub != null) {
			grafanaStub.stop(0);
		}
	}

	@DynamicPropertySource
	static void grafanaStubProperties(DynamicPropertyRegistry registry) throws IOException {
		if (grafanaStub == null) {
			grafanaStub = HttpServer.create(new InetSocketAddress(0), 0);
			grafanaStub.createContext("/", exchange -> {
				String authUser = exchange.getRequestHeaders().getFirst("X-WEBAUTH-USER");
				String province = exchange.getRequestURI().getQuery() == null
						? ""
						: exchange.getRequestURI().getQuery();
				byte[] body = ("<html>Grafana stub user=" + authUser + " q=" + province + "</html>")
						.getBytes(StandardCharsets.UTF_8);
				exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
				exchange.sendResponseHeaders(200, body.length);
				try (OutputStream os = exchange.getResponseBody()) {
					os.write(body);
				}
			});
			grafanaStub.start();
			grafanaPort = grafanaStub.getAddress().getPort();
		}
		registry.add("app.grafana.internal-url", () -> "http://localhost:" + grafanaPort);
	}

	@Test
	void embedConfigWithoutJwtReturns401() throws Exception {
		mockMvc.perform(get("/api/internal/dashboard/grafana-embed-config"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void officerCannotAccessEmbedConfig() throws Exception {
		mockMvc.perform(get("/api/internal/dashboard/grafana-embed-config")
						.header("Authorization", "Bearer " + loginToken("officer.demo")))
				.andExpect(status().isForbidden());
	}

	@Test
	void wardCommanderEmbedConfigLocksScope() throws Exception {
		mockMvc.perform(get("/api/internal/dashboard/grafana-embed-config")
						.header("Authorization", "Bearer " + loginToken("commander.ward.demo")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.provinceId", is("12")))
				.andExpect(jsonPath("$.wardId", is("7948")))
				.andExpect(jsonPath("$.canChangeProvince", is(false)))
				.andExpect(jsonPath("$.canChangeWard", is(false)))
				.andExpect(jsonPath("$.iframeBasePath", is("/api/internal/dashboard/grafana")))
				.andExpect(jsonPath("$.iframePath", containsString("kiosk")))
				.andExpect(jsonPath("$.iframePath", containsString("theme=light")))
				.andExpect(jsonPath("$.iframePath", containsString("_dash.hideVariables=true")));
	}

	@Test
	void wardCommanderTamperedProvinceIsIgnored() throws Exception {
		mockMvc.perform(get("/api/internal/dashboard/grafana-embed-config")
						.header("Authorization", "Bearer " + loginToken("commander.ward.demo"))
						.param("provinceId", "11")
						.param("wardId", "2572"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.provinceId", is("12")))
				.andExpect(jsonPath("$.wardId", is("7948")));
	}

	@Test
	void provinceCommanderCanPickWard() throws Exception {
		mockMvc.perform(get("/api/internal/dashboard/grafana-embed-config")
						.header("Authorization", "Bearer " + loginToken("commander.province.demo"))
						.param("provinceId", "12")
						.param("wardId", "7948"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.provinceId", is("12")))
				.andExpect(jsonPath("$.wardId", is("7948")))
				.andExpect(jsonPath("$.canChangeProvince", is(false)))
				.andExpect(jsonPath("$.canChangeWard", is(true)));
	}

	@Test
	void nationalCommanderCanChangeBothPickers() throws Exception {
		mockMvc.perform(get("/api/internal/dashboard/grafana-embed-config")
						.header("Authorization", "Bearer " + loginToken("commander.national.demo")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.canChangeProvince", is(true)))
				.andExpect(jsonPath("$.canChangeWard", is(true)));
	}

	@Test
	void proxyWithoutCookieReturns401() throws Exception {
		mockMvc.perform(get("/api/internal/dashboard/grafana/d/ffqt9q8wsc1s0c/crime-report-number"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void proxyForwardsWithSessionCookieAndScopeVars() throws Exception {
		String token = loginToken("commander.ward.demo");

		var sessionResult = mockMvc.perform(post("/api/internal/dashboard/grafana-session")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isNoContent())
				.andExpect(cookie().exists("GRAFANA_PROXY"))
				.andReturn();

		String cookie = sessionResult.getResponse().getCookie("GRAFANA_PROXY").getValue();

		mockMvc.perform(get("/api/internal/dashboard/grafana/d/ffqt9q8wsc1s0c/crime-report-number")
						.cookie(new jakarta.servlet.http.Cookie("GRAFANA_PROXY", cookie))
						.param("var-provinceId", "99")
						.param("var-wardId", "9999"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("commander.ward.demo")))
				.andExpect(content().string(containsString("var-provinceId=12")))
				.andExpect(content().string(containsString("var-wardId=7948")));
	}

	@Test
	void grafanaLiveEndpointReturns204WithoutProxying() throws Exception {
		String token = loginToken("commander.ward.demo");

		var sessionResult = mockMvc.perform(post("/api/internal/dashboard/grafana-session")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isNoContent())
				.andReturn();

		String cookie = sessionResult.getResponse().getCookie("GRAFANA_PROXY").getValue();

		mockMvc.perform(get("/api/internal/dashboard/grafana/api/live/ws")
						.cookie(new jakarta.servlet.http.Cookie("GRAFANA_PROXY", cookie)))
				.andExpect(status().isNoContent());
	}

	@Test
	void sessionEndpointSetsHttpOnlyCookieOnProxyPath() throws Exception {
		mockMvc.perform(post("/api/internal/dashboard/grafana-session")
						.header("Authorization", "Bearer " + loginToken("commander.province.demo"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"provinceId\":\"12\"}"))
				.andExpect(status().isNoContent())
				.andExpect(header().string("Set-Cookie", containsString("GRAFANA_PROXY=")))
				.andExpect(header().string("Set-Cookie", containsString("Path=/api/internal/dashboard/grafana")))
				.andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
				.andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.not(containsString("Secure"))));
	}

	private String loginToken(String username) {
		return loginHandler.handle(new LoginCommand(username, "Password123!")).accessToken();
	}
}
