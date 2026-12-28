package com.crime_report.modules.reportCase.closure;

import com.crime_report.modules.evidence.service.StoredObjectContent;
import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.evidence.business.command.ConfirmInternalEvidenceUploadHandler;
import com.crime_report.modules.evidence.business.command.ConfirmEvidenceUploadCommand;
import com.crime_report.modules.evidence.business.command.InitiateInternalEvidenceUploadHandler;
import com.crime_report.modules.evidence.webmodels.EvidenceFileMetadataRequest;
import com.crime_report.modules.evidence.webmodels.InitiateInternalEvidenceUploadRequest;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.service.StoredObjectMetadata;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@TestPropertySource(properties = {
		"spring.datasource.url=jdbc:h2:mem:report_case_test_reopen_case;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"app.evidence.storage.mode=local",
		"app.evidence.storage.local.public-base-url=http://localhost:8080"
})
class ReopenCaseIntegrationTest {

	private static final UUID OFFICER_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID WARD_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final byte[] EVIDENCE_BYTES = "reopen-evidence".getBytes(StandardCharsets.UTF_8);

	@MockitoBean
	EvidenceStorageService storageService;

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
	private InitiateInternalEvidenceUploadHandler initiateEvidenceHandler;

	@Autowired
	private ConfirmInternalEvidenceUploadHandler confirmEvidenceHandler;

	@Autowired
	private WebApplicationContext webApplicationContext;

	private MockMvc mockMvc;
	private String officerToken;
	private String citizenToken;
	private UUID citizenUserId;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();

		officerToken = loginHandler.handle(new LoginCommand("officer.demo", "Password123!")).accessToken();

		when(storageService.buildStorageKey(any(), any(), anyString()))
				.thenAnswer(inv -> "cases/" + inv.getArgument(0) + "/" + inv.getArgument(1) + "_" + inv.getArgument(2));
		when(storageService.bucket()).thenReturn("evidence");
		when(storageService.createPresignedPutUrl(anyString(), anyString(), anyInt()))
				.thenAnswer(inv -> inv.getArgument(1));
		when(storageService.getObjectMetadata(anyString()))
				.thenAnswer(inv -> Optional.of(new StoredObjectMetadata(EVIDENCE_BYTES.length, "application/pdf")));
		when(storageService.objectExists(anyString())).thenReturn(true);
		doAnswer(inv -> null).when(storageService).writeObject(anyString(), any(), anyLong());
		doAnswer(inv -> Optional.of(new com.crime_report.modules.evidence.service.StoredObjectContent(
				new ByteArrayInputStream(EVIDENCE_BYTES),
				EVIDENCE_BYTES.length,
				"application/pdf"))).when(storageService).openObject(anyString());

		TestSecurityContext.setJwt(jwtDecoder.decode(officerToken), jwtAuthenticationConverter);

		String suffix = UUID.randomUUID().toString().substring(0, 8);
		var citizen = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"reopen.citizen." + suffix,
				"reopen." + suffix + "@test.local"));
		citizenToken = citizen.accessToken();
		citizenUserId = jdbc.queryForObject(
				"SELECT id FROM users WHERE username = ?",
				UUID.class,
				"reopen.citizen." + suffix);
	}

	@Test
	void closeReopenEvidenceAndReclose_restoresStatusAndLatestClosureVisible() throws Exception {
		String caseCode = "RC-REOPEN-001";
		UUID caseId = insertCase(caseCode, InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION);

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/close")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"toStatus\":\"RESOLVED\",\"version\":1,\"description\":\"Lần đóng đầu\"}"))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/reopen")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"version\":2}"))
				.andExpect(status().isOk());

		String statusAfterReopen = jdbc.queryForObject(
				"SELECT status FROM report_cases WHERE id = ?",
				String.class,
				caseId);
		assertThat(statusAfterReopen).isEqualTo(InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name());

		TestSecurityContext.setJwt(jwtDecoder.decode(officerToken), jwtAuthenticationConverter);
		var initiateEvidence = initiateEvidenceHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				false,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest(
								"append.pdf", "application/pdf", EVIDENCE_BYTES.length),
				}));
		String evidenceId = initiateEvidence.uploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/internal/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + officerToken)
						.contentType("application/pdf")
						.content(EVIDENCE_BYTES))
				.andExpect(status().isNoContent());

		TestSecurityContext.setJwt(jwtDecoder.decode(officerToken), jwtAuthenticationConverter);
		confirmEvidenceHandler.handle(new ConfirmEvidenceUploadCommand(evidenceId));

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/close")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"toStatus\":\"RESOLVED\",\"version\":3,\"description\":\"Lần đóng thứ hai\"}"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/citizen/report-cases/" + caseCode)
						.header("Authorization", "Bearer " + citizenToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.closureResult.description").value("Lần đóng thứ hai"));

		Integer closedEvents = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = 'CASE_CLOSED'",
				Integer.class,
				caseId);
		assertThat(closedEvents).isEqualTo(2);

		Integer activeClosures = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_closure_results WHERE case_id = ? AND superseded_at IS NULL",
				Integer.class,
				caseId);
		assertThat(activeClosures).isEqualTo(1);
	}

	private UUID insertCase(String caseCode, InternalCaseStatus status) {
		UUID caseId = UUID.randomUUID();
		Instant now = Instant.now();
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    handling_unit_id, receiving_unit_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				"Reopen case integration test",
				Timestamp.from(now),
				Timestamp.from(now),
				status.name(),
				false,
				false,
				false,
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
		jdbc.update(
				"INSERT INTO citizen_case_links (id, subject_lookup_key, case_id, created_at) VALUES (?, ?, ?, ?)",
				UUID.randomUUID(),
				"stub-subject:" + citizenUserId,
				caseId,
				Timestamp.from(now));
		return caseId;
	}
}
