package com.crime_report.modules.reportCase.note;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.CitizenTestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InternalCaseNoteIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID OFFICER_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID INVESTIGATOR_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000003");
	private static final UUID DISPATCHER_ROLE_ID = UUID.fromString("a0000001-0000-4000-8000-000000000004");
	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID WARD_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000001");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private WebApplicationContext webApplicationContext;

	private MockMvc mockMvc;
	private String officerToken;
	private String citizenToken;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();

		var officerLogin = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));
		officerToken = officerLogin.accessToken();

		var citizen = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"notes.citizen." + UUID.randomUUID().toString().substring(0, 8),
				"notes." + UUID.randomUUID().toString().substring(0, 8) + "@test.local"));
		citizenToken = citizen.accessToken();
	}

	@Test
	void createUpdateAndListVersions_succeedsForCaseStaff() throws Exception {
		UUID caseId = insertAssignedCase("RC-NOTE-001", InternalCaseStatus.VERIFYING);

		String createJson = mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/notes")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"bodyHtml\":\"<p>Initial note</p>\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.currentVersion").value(1))
				.andExpect(jsonPath("$.bodyHtml").value("<p>Initial note</p>"))
				.andReturn()
				.getResponse()
				.getContentAsString();

		UUID noteId = parseNoteId(createJson);

		Integer noteCreatedEvents = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = 'NOTE_CREATED'",
				Integer.class,
				caseId);
		assertThat(noteCreatedEvents).isEqualTo(1);

		mockMvc.perform(get("/api/internal/report-cases/" + caseId + "/notes")
						.header("Authorization", "Bearer " + officerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));

		mockMvc.perform(put("/api/internal/report-cases/" + caseId + "/notes/" + noteId)
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"bodyHtml\":\"<p>Updated note</p>\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.currentVersion").value(2))
				.andExpect(jsonPath("$.bodyHtml").value("<p>Updated note</p>"));

		mockMvc.perform(put("/api/internal/report-cases/" + caseId + "/notes/" + noteId)
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"bodyHtml\":\"<p>Third version</p>\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.currentVersion").value(3))
				.andExpect(jsonPath("$.bodyHtml").value("<p>Third version</p>"));

		mockMvc.perform(get("/api/internal/report-cases/" + caseId + "/notes/" + noteId + "/versions")
						.header("Authorization", "Bearer " + officerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[0].version").value(1))
				.andExpect(jsonPath("$[0].editedByUsername").value("officer.demo"))
				.andExpect(jsonPath("$[1].version").value(2))
				.andExpect(jsonPath("$[2].version").value(3));

		Integer noteUpdatedEvents = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = 'NOTE_UPDATED'",
				Integer.class,
				caseId);
		assertThat(noteUpdatedEvents).isEqualTo(2);
	}

	@Test
	void updateWithUnchangedBody_doesNotCreateNewVersion() throws Exception {
		UUID caseId = insertAssignedCase("RC-NOTE-NOOP", InternalCaseStatus.VERIFYING);

		String createJson = mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/notes")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"bodyHtml\":\"<p>Stable note</p>\"}"))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		UUID noteId = parseNoteId(createJson);

		mockMvc.perform(put("/api/internal/report-cases/" + caseId + "/notes/" + noteId)
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"bodyHtml\":\"<p>Stable note</p>\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.currentVersion").value(1));

		Integer noteUpdatedEvents = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = 'NOTE_UPDATED'",
				Integer.class,
				caseId);
		assertThat(noteUpdatedEvents).isZero();
	}

	@Test
	void createWhenNotOnCaseStaff_returnsForbidden() throws Exception {
		UUID caseId = insertUnassignedCase("RC-NOTE-NOSTAFF", InternalCaseStatus.VERIFYING);

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/notes")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"bodyHtml\":\"<p>Not staff</p>\"}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void createWithoutChangeStatusPermission_returnsForbidden() throws Exception {
		UUID caseId = insertUnassignedCase("RC-NOTE-NOCHST", InternalCaseStatus.VERIFYING);
		jdbc.update("DELETE FROM user_roles WHERE user_id = ?", INVESTIGATOR_DEMO_ID);
		jdbc.update(
				"INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)",
				INVESTIGATOR_DEMO_ID,
				DISPATCHER_ROLE_ID);
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, INVESTIGATOR_DEMO_ID);

		var login = loginHandler.handle(new LoginCommand("investigator.demo", "Password123!"));
		String dispatcherToken = login.accessToken();

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/notes")
						.header("Authorization", "Bearer " + dispatcherToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"bodyHtml\":\"<p>Dispatcher attempt</p>\"}"))
				.andExpect(status().isForbidden());

		jdbc.update("DELETE FROM user_roles WHERE user_id = ?", INVESTIGATOR_DEMO_ID);
		jdbc.update(
				"INSERT INTO user_roles (user_id, role_id) VALUES (?, 'a0000001-0000-4000-8000-000000000003')",
				INVESTIGATOR_DEMO_ID);
	}

	@Test
	void createOnClosedCase_returnsBadRequest() throws Exception {
		UUID caseId = insertAssignedCase("RC-NOTE-CLOSED", InternalCaseStatus.RESOLVED);

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/notes")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"bodyHtml\":\"<p>Should fail</p>\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void updateOnClosedCase_returnsBadRequest() throws Exception {
		UUID caseId = insertAssignedCase("RC-NOTE-CLOSED-UPD", InternalCaseStatus.VERIFYING);

		String createJson = mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/notes")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"bodyHtml\":\"<p>Note</p>\"}"))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		UUID noteId = parseNoteId(createJson);

		jdbc.update("UPDATE report_cases SET status = ? WHERE id = ?", InternalCaseStatus.RESOLVED.name(), caseId);

		mockMvc.perform(put("/api/internal/report-cases/" + caseId + "/notes/" + noteId)
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"bodyHtml\":\"<p>Blocked</p>\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void citizenToken_isForbidden() throws Exception {
		UUID caseId = insertAssignedCase("RC-NOTE-CITIZEN", InternalCaseStatus.VERIFYING);

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/notes")
						.header("Authorization", "Bearer " + citizenToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"bodyHtml\":\"<p>Citizen attempt</p>\"}"))
				.andExpect(status().isForbidden());
	}

	private static UUID parseNoteId(String json) {
		int idStart = json.indexOf("\"id\":\"") + 6;
		return UUID.fromString(json.substring(idStart, idStart + 36));
	}

	private UUID insertAssignedCase(String caseCode, InternalCaseStatus status) {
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
				caseCode,
				CATEGORY_ID,
				"Internal notes test",
				Timestamp.from(now),
				Timestamp.from(now),
				status.name(),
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

	private UUID insertUnassignedCase(String caseCode, InternalCaseStatus status) {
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
				caseCode,
				CATEGORY_ID,
				"Internal notes test",
				Timestamp.from(now),
				Timestamp.from(now),
				status.name(),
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
		return caseId;
	}
}
