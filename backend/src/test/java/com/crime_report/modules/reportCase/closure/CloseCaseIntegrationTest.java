package com.crime_report.modules.reportCase.closure;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.service.StoredObjectContent;
import com.crime_report.modules.evidence.service.StoredObjectMetadata;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.closure.ClosureResultConstants;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.CitizenTestFixtures;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = {
		"app.evidence.storage.mode=local",
		"app.evidence.storage.local.public-base-url=http://localhost:8080"
})
class CloseCaseIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID OFFICER_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID WARD_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final byte[] PDF_BYTES = "closure-result-pdf".getBytes(StandardCharsets.UTF_8);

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

		String suffix = UUID.randomUUID().toString().substring(0, 8);
		var citizen = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"close.citizen." + suffix,
				"close." + suffix + "@test.local"));
		citizenToken = citizen.accessToken();
		citizenUserId = jdbc.queryForObject(
				"SELECT id FROM users WHERE username = ?",
				UUID.class,
				"close.citizen." + suffix);

		when(storageService.bucket()).thenReturn("test-bucket");
		when(storageService.createPresignedPutUrl(anyString(), anyString(), anyInt()))
				.thenReturn("https://bucket.s3.test/presigned");
		when(storageService.getObjectMetadata(anyString()))
				.thenReturn(Optional.of(new StoredObjectMetadata(PDF_BYTES.length, "application/pdf")));
		doAnswer(inv -> null).when(storageService).writeObject(anyString(), any(), anyLong());
		when(storageService.openObject(anyString())).thenAnswer(invocation -> Optional.of(
				new StoredObjectContent(
						new ByteArrayInputStream(PDF_BYTES),
						PDF_BYTES.length,
						"application/pdf")));
	}

	@Test
	void resolvedWithoutDescriptionOrFile_returnsBadRequest() throws Exception {
		UUID caseId = insertCase("RC-CLOSE-400", InternalCaseStatus.VERIFYING, "RC-CLOSE-400");

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/close")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"toStatus\":\"RESOLVED\",\"version\":1}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void resolvedWithDescription_persistsClosureAndCitizenSeesResult() throws Exception {
		String caseCode = "RC-CLOSE-OK";
		UUID caseId = insertCase(caseCode, InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION, caseCode);

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/close")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"toStatus\":\"RESOLVED\",\"version\":1,\"description\":\"Đã xử lý xong\"}"))
				.andExpect(status().isNoContent());

		Integer closedEvents = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = 'CASE_CLOSED'",
				Integer.class,
				caseId);
		assertThat(closedEvents).isEqualTo(1);

		mockMvc.perform(get("/api/citizen/report-cases/" + caseCode)
						.header("Authorization", "Bearer " + citizenToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.closureResult.description").value("Đã xử lý xong"))
				.andExpect(jsonPath("$.closureResult.hasFile").value(false));
	}

	@Test
	void spamClose_usesFixedCitizenText() throws Exception {
		String caseCode = "RC-CLOSE-SPAM";
		UUID caseId = insertCase(caseCode, InternalCaseStatus.VERIFYING, caseCode);

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/close")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"toStatus\":\"SPAM\",\"version\":1,\"description\":\"ignored by client\"}"))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/citizen/report-cases/" + caseCode)
						.header("Authorization", "Bearer " + citizenToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.closureResult.description")
						.value(ClosureResultConstants.SPAM_CITIZEN_DESCRIPTION));
	}

	@Test
	void spamWhileWaitingForTransfer_returnsBadRequest() throws Exception {
		UUID caseId = insertCase("RC-CLOSE-SPAM-PEND", InternalCaseStatus.WAITING_FOR_TRANSFER, "RC-CLOSE-SPAM-PEND");

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/close")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"toStatus\":\"SPAM\",\"version\":1}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void resolvedWhileWaitingForTransfer_returnsBadRequest() throws Exception {
		UUID caseId = insertCase("RC-CLOSE-RES-PEND", InternalCaseStatus.WAITING_FOR_TRANSFER, "RC-CLOSE-RES-PEND");

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/close")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"toStatus\":\"RESOLVED\",\"version\":1,\"description\":\"Không được đóng khi đang chờ chuyển\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void patchResolvedWithoutCloseEndpoint_returnsBadRequest() throws Exception {
		UUID caseId = insertCase("RC-CLOSE-PATCH", InternalCaseStatus.VERIFYING, "RC-CLOSE-PATCH");

		mockMvc.perform(patch("/api/internal/report-cases/" + caseId + "/status")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"toStatus\":\"RESOLVED\",\"version\":1}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void resolvedWithAttachment_allowsDownloadForCitizen() throws Exception {
		String caseCode = "RC-CLOSE-FILE";
		UUID caseId = insertCase(caseCode, InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION, caseCode);

		String initiateJson = mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/closure-attachments/initiate")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"fileName\":\"result.pdf\",\"mimeType\":\"application/pdf\",\"fileSize\":"
								+ PDF_BYTES.length + "}"))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();

		UUID attachmentId = parseAttachmentId(initiateJson);

		mockMvc.perform(put("/api/internal/closure-attachments/" + attachmentId + "/content")
						.header("Authorization", "Bearer " + officerToken)
						.contentType("application/pdf")
						.content(PDF_BYTES))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/internal/closure-attachments/" + attachmentId + "/confirm-upload")
						.header("Authorization", "Bearer " + officerToken))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/close")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"toStatus\":\"RESOLVED\",\"version\":1,\"attachmentId\":\""
								+ attachmentId + "\"}"))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/citizen/report-cases/" + caseCode)
						.header("Authorization", "Bearer " + citizenToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.closureResult.hasFile").value(true))
				.andExpect(jsonPath("$.closureResult.fileName").value("result.pdf"));

		mockMvc.perform(get("/api/citizen/report-cases/" + caseCode + "/closure-file")
						.header("Authorization", "Bearer " + citizenToken))
				.andExpect(status().isOk());
	}

	@Test
	void closureUploadUsesStorageUrl_andConfirmRejectsWrongSize() throws Exception {
		UUID caseId = insertCase("RC-CLOSE-S3", InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION, "RC-CLOSE-S3");

		String initiateJson = mockMvc.perform(post("/api/internal/report-cases/" + caseId + "/closure-attachments/initiate")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"fileName\":\"result.pdf\",\"mimeType\":\"application/pdf\",\"fileSize\":999}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.uploadUrl").value("https://bucket.s3.test/presigned"))
				.andReturn()
				.getResponse()
				.getContentAsString();

		mockMvc.perform(post("/api/internal/closure-attachments/" + parseAttachmentId(initiateJson) + "/confirm-upload")
						.header("Authorization", "Bearer " + officerToken))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].code").value("size_mismatch"));
	}

	private static UUID parseAttachmentId(String json) {
		int idStart = json.indexOf("\"attachmentId\":\"") + 16;
		if (idStart < 16) {
			idStart = json.indexOf("\"id\":\"") + 6;
		}
		return UUID.fromString(json.substring(idStart, idStart + 36));
	}

	private UUID insertCase(String caseCode, InternalCaseStatus status, String linkCaseCode) {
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
				"Close case integration test",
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
		jdbc.update(
				"INSERT INTO citizen_case_links (id, subject_lookup_key, case_id, created_at) VALUES (?, ?, ?, ?)",
				UUID.randomUUID(),
				"stub-subject:" + citizenUserId,
				caseId,
				Timestamp.from(now));
		return caseId;
	}
}
