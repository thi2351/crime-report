package com.crime_report.modules.evidence.business.command;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.evidence.service.StoredObjectContent;
import com.crime_report.testsupport.UrgencyTestFixtures;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.evidence.business.query.GetEvidenceContentHandler;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.service.StoredObjectMetadata;
import com.crime_report.modules.evidence.webmodels.EvidenceFileMetadataRequest;
import com.crime_report.modules.evidence.webmodels.InitiateInternalEvidenceUploadRequest;
import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseHandler;
import com.crime_report.modules.reportCase.lifecycle.GetCitizenReportCaseDetailQueryHandler;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.CitizenTestFixtures;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = {
		"app.evidence.storage.mode=local",
		"app.evidence.storage.local.public-base-url=http://localhost:8080"
})
class ConfirmInternalEvidenceUploadIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID OFFICER_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID WARD_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final byte[] TWELVE_BYTE_PDF = "012345678901".getBytes(StandardCharsets.UTF_8);

	@MockitoBean
	EvidenceStorageService storageService;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private InitiateInternalEvidenceUploadHandler initiateHandler;

	@Autowired
	private ConfirmInternalEvidenceUploadHandler confirmHandler;

	@Autowired
	private UploadEvidenceContentHandler uploadContentHandler;

	@Autowired
	private GetEvidenceContentHandler citizenContentHandler;

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private GetCitizenReportCaseDetailQueryHandler citizenDetailHandler;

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

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();

		when(storageService.buildStorageKey(any(), any(), anyString()))
				.thenAnswer(inv -> "cases/" + inv.getArgument(0) + "/" + inv.getArgument(1) + "_" + inv.getArgument(2));
		when(storageService.bucket()).thenReturn("evidence");
		when(storageService.createPresignedPutUrl(anyString(), anyString(), anyInt()))
				.thenAnswer(inv -> inv.getArgument(1));
		when(storageService.getObjectMetadata(anyString()))
				.thenAnswer(inv -> Optional.of(new StoredObjectMetadata(TWELVE_BYTE_PDF.length, "application/pdf")));
		doAnswer(inv -> Optional.of(new com.crime_report.modules.evidence.service.StoredObjectContent(
				new ByteArrayInputStream(TWELVE_BYTE_PDF),
				TWELVE_BYTE_PDF.length,
				"application/pdf"))).when(storageService).openObject(anyString());

		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));
		officerToken = login.accessToken();
		TestSecurityContext.setJwt(jwtDecoder.decode(officerToken), jwtAuthenticationConverter);
	}

	@Test
	void initiatePutConfirm_marksInternalEvidenceUploaded() throws Exception {
		UUID caseId = insertAssignedCase("RC-INT-CONF-001", InternalCaseStatus.VERIFYING);

		var initiate = initiateHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				false,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("report.pdf", "application/pdf", TWELVE_BYTE_PDF.length),
				}));
		String friendlyEvidenceId = initiate.uploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/internal/evidences/" + friendlyEvidenceId + "/content")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_PDF)
						.content(TWELVE_BYTE_PDF))
				.andExpect(status().isNoContent());

		TestSecurityContext.setJwt(jwtDecoder.decode(officerToken), jwtAuthenticationConverter);
		var result = confirmHandler.handle(new ConfirmEvidenceUploadCommand(friendlyEvidenceId));
		assertThat(result.uploadStatus()).isEqualTo(EvidenceUploadStatus.Uploaded);

		String status = jdbc.queryForObject(
				"SELECT upload_status FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				friendlyEvidenceId);
		assertThat(status).isEqualTo(EvidenceUploadStatus.Uploaded.name());

		Integer addedEvents = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = 'EVIDENCE_ADDED'",
				Integer.class,
				caseId);
		assertThat(addedEvents).isEqualTo(1);
	}

	@Test
	void putContent_rejectsWhenAlreadyUploaded() throws Exception {
		UUID caseId = insertAssignedCase("RC-INT-CONF-PUT", InternalCaseStatus.VERIFYING);
		var initiate = initiateHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				false,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("report.pdf", "application/pdf", TWELVE_BYTE_PDF.length),
				}));
		String friendlyEvidenceId = initiate.uploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/internal/evidences/" + friendlyEvidenceId + "/content")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_PDF)
						.content(TWELVE_BYTE_PDF))
				.andExpect(status().isNoContent());

		TestSecurityContext.setJwt(jwtDecoder.decode(officerToken), jwtAuthenticationConverter);
		confirmHandler.handle(new ConfirmEvidenceUploadCommand(friendlyEvidenceId));

		mockMvc.perform(put("/api/internal/evidences/" + friendlyEvidenceId + "/content")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_PDF)
						.content(TWELVE_BYTE_PDF))
				.andExpect(status().isForbidden());
	}

	@Test
	void confirm_isIdempotentWhenAlreadyUploaded() throws Exception {
		UUID caseId = insertAssignedCase("RC-INT-CONF-RECONF", InternalCaseStatus.VERIFYING);
		var initiate = initiateHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				false,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("report.pdf", "application/pdf", TWELVE_BYTE_PDF.length),
				}));
		String friendlyEvidenceId = initiate.uploadUrls().get(0).friendlyEvidenceId();

		uploadContentHandler.handleInternal(
				friendlyEvidenceId, new ByteArrayInputStream(TWELVE_BYTE_PDF), TWELVE_BYTE_PDF.length);
		confirmHandler.handle(new ConfirmEvidenceUploadCommand(friendlyEvidenceId));

		Object firstConfirmedAt = jdbc.queryForObject(
				"SELECT confirmed_at FROM evidence_files WHERE friendly_evidence_id = ?",
				Object.class,
				friendlyEvidenceId);

		TestSecurityContext.setJwt(jwtDecoder.decode(officerToken), jwtAuthenticationConverter);
		var second = confirmHandler.handle(new ConfirmEvidenceUploadCommand(friendlyEvidenceId));

		assertThat(second.uploadStatus()).isEqualTo(EvidenceUploadStatus.Uploaded);
		assertThat(jdbc.queryForObject(
				"SELECT confirmed_at FROM evidence_files WHERE friendly_evidence_id = ?",
				Object.class,
				friendlyEvidenceId)).isEqualTo(firstConfirmedAt);
	}

	@Test
	void initiatePutConfirm_succeedsWhenCaseTransferred() throws Exception {
		UUID caseId = insertAssignedCase("RC-INT-CONF-002", InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION);

		var initiate = initiateHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				false,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("report.pdf", "application/pdf", TWELVE_BYTE_PDF.length),
				}));
		String friendlyEvidenceId = initiate.uploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/internal/evidences/" + friendlyEvidenceId + "/content")
						.header("Authorization", "Bearer " + officerToken)
						.contentType(MediaType.APPLICATION_PDF)
						.content(TWELVE_BYTE_PDF))
				.andExpect(status().isNoContent());

		TestSecurityContext.setJwt(jwtDecoder.decode(officerToken), jwtAuthenticationConverter);
		var result = confirmHandler.handle(new ConfirmEvidenceUploadCommand(friendlyEvidenceId));
		assertThat(result.uploadStatus()).isEqualTo(EvidenceUploadStatus.Uploaded);
	}

	@Test
	void confirmEndpoint_returnsJsonBody() throws Exception {
		UUID caseId = insertAssignedCase("RC-INT-CONF-003", InternalCaseStatus.VERIFYING);

		var initiate = initiateHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				true,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("shared.pdf", "application/pdf", TWELVE_BYTE_PDF.length),
				}));
		String friendlyEvidenceId = initiate.uploadUrls().get(0).friendlyEvidenceId();

		TestSecurityContext.setJwt(jwtDecoder.decode(officerToken), jwtAuthenticationConverter);
		uploadContentHandler.handleInternal(friendlyEvidenceId, new ByteArrayInputStream(TWELVE_BYTE_PDF), TWELVE_BYTE_PDF.length);

		mockMvc.perform(post("/api/internal/evidences/" + friendlyEvidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + officerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.friendlyEvidenceId").value(friendlyEvidenceId))
				.andExpect(jsonPath("$.uploadStatus").value("Uploaded"))
				.andExpect(jsonPath("$.uploadedAt").exists());
	}

	@Test
	void citizenVisibility_respectsOfficerUploadFlag() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"vis.citizen", "vis.citizen@test.local"));
		String citizenToken = registered.accessToken();
		TestSecurityContext.setJwt(jwtDecoder.decode(citizenToken), jwtAuthenticationConverter);
		UUID citizenId = UUID.fromString(jwtDecoder.decode(citizenToken).getSubject());
		String lookupKey = new StubSubjectLookupKeyDeriver().compute(citizenId);

		var submitted = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Officer evidence visibility test",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				UrgencyTestFixtures.noAnswers(),
				List.of(),
				true,
				lookupKey));

		UUID caseId = jdbc.queryForObject(
				"SELECT id FROM report_cases WHERE case_code = ?",
				UUID.class,
				submitted.caseCode());
		UUID officerId = UUID.fromString(jwtDecoder.decode(officerToken).getSubject());
		jdbc.update(
				"""
				UPDATE report_cases
				SET status = ?, handling_unit_id = ?
				WHERE id = ?
				""",
				InternalCaseStatus.VERIFYING.name(),
				WARD_UNIT_ID,
				caseId);
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, officerId);

		TestSecurityContext.setJwt(jwtDecoder.decode(officerToken), jwtAuthenticationConverter);
		var hiddenInitiate = initiateHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				false,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("hidden.pdf", "application/pdf", TWELVE_BYTE_PDF.length),
				}));
		String hiddenId = hiddenInitiate.uploadUrls().get(0).friendlyEvidenceId();
		uploadContentHandler.handleInternal(hiddenId, new ByteArrayInputStream(TWELVE_BYTE_PDF), TWELVE_BYTE_PDF.length);
		confirmHandler.handle(new ConfirmEvidenceUploadCommand(hiddenId));

		TestSecurityContext.setJwt(jwtDecoder.decode(citizenToken), jwtAuthenticationConverter);
		var detailAfterHidden = citizenDetailHandler.handle(submitted.caseCode());
		assertThat(detailAfterHidden.evidence()).isEmpty();
		assertThatThrownBy(() -> citizenContentHandler.handle(hiddenId))
				.isInstanceOf(ValidatorException.class);

		TestSecurityContext.setJwt(jwtDecoder.decode(officerToken), jwtAuthenticationConverter);
		var sharedInitiate = initiateHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				true,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("shared.pdf", "application/pdf", TWELVE_BYTE_PDF.length),
				}));
		String sharedId = sharedInitiate.uploadUrls().get(0).friendlyEvidenceId();
		uploadContentHandler.handleInternal(sharedId, new ByteArrayInputStream(TWELVE_BYTE_PDF), TWELVE_BYTE_PDF.length);
		confirmHandler.handle(new ConfirmEvidenceUploadCommand(sharedId));

		TestSecurityContext.setJwt(jwtDecoder.decode(citizenToken), jwtAuthenticationConverter);
		var detailAfterShared = citizenDetailHandler.handle(submitted.caseCode());
		assertThat(detailAfterShared.evidence()).hasSize(1);
		var content = citizenContentHandler.handle(sharedId);
		assertThat(content.fileName()).isEqualTo("shared.pdf");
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
				"Internal evidence confirm test",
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
}
