package com.crime_report.modules.evidence.business.command;

import com.crime_report.testsupport.UrgencyTestFixtures;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.webModels.InitiateEvidenceUploadRequest;
import com.crime_report.modules.evidence.webModels.EvidenceFileMetadataRequest;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.modules.reportCase.docEntities.repository.CitizenCaseLinkJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ValidatorException;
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

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:report_case_test_evidence_initiate;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class InitiateCitizenEvidenceUploadIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");

	@MockitoBean
	EvidenceStorageService storageService;

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private InitiateCitizenEvidenceUploadHandler initiateHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private CitizenCaseLinkJdbcRepository citizenCaseLinkRepository;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private WebApplicationContext webApplicationContext;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();
		when(storageService.buildStorageKey(any(), any(), anyString()))
				.thenAnswer(inv -> "cases/" + inv.getArgument(0) + "/" + inv.getArgument(1) + "_" + inv.getArgument(2));
		when(storageService.bucket()).thenReturn("evidence");
		when(storageService.createPresignedPutUrl(anyString(), any(), anyInt(), any()))
				.thenAnswer(inv -> "https://storage.test/upload/" + inv.getArgument(0));
	}

	@Test
	void initiateUpload_returnsOneUrlPerFile() {
		var registered = registerAndAuthenticate("initiate.happy", "initiate.happy@test.local");
		String caseCode = submitOpenCase(registered);

		var response = initiateHandler.handle(caseCode, new InitiateEvidenceUploadRequest(new EvidenceFileMetadataRequest[] {
				new EvidenceFileMetadataRequest("photo.jpg", "image/jpeg", 1024),
				new EvidenceFileMetadataRequest("clip.mp4", "video/mp4", 2048),
		}));

		assertThat(response.uploadUrls()).hasSize(2);
		assertThat(response.uploadUrls().get(0).friendlyEvidenceId()).isNotBlank();
		assertThat(response.uploadUrls().get(1).friendlyEvidenceId()).isNotBlank();
		assertThat(response.uploadUrls().get(0).friendlyEvidenceId())
				.isNotEqualTo(response.uploadUrls().get(1).friendlyEvidenceId());
		assertThat(response.uploadUrls().get(0).uploadUrl()).startsWith("https://storage.test/upload/");

		Integer pendingCount = jdbc.queryForObject(
				"SELECT COUNT(*) FROM evidence_files WHERE case_id = (SELECT id FROM report_cases WHERE case_code = ?) AND upload_status = 'PendingUpload'",
				Integer.class,
				caseCode);
		assertThat(pendingCount).isEqualTo(2);
	}

	@Test
	void initiateUpload_nonOwnerGetsNotFound() {
		var owner = registerHandler.handle(CitizenTestFixtures.registerCommand("init.owner", "init.owner@test.local"));
		registerAndAuthenticate("init.other", "init.other@test.local");
		String caseCode = insertOwnedCase(owner.accessToken(), "RC-INIT-404", InternalCaseStatus.NEW);

		assertThatThrownBy(() -> initiateHandler.handle(caseCode, new InitiateEvidenceUploadRequest(new EvidenceFileMetadataRequest[] {
				new EvidenceFileMetadataRequest("photo.jpg", "image/jpeg", 1024),
		})))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value()).isEqualTo(404));

		assertThat(countEvidenceForCase(caseCode)).isZero();
	}

	@Test
	void initiateUpload_closedCaseReturnsBadRequest() {
		var registered = registerAndAuthenticate("init.closed", "init.closed@test.local");
		String caseCode = insertOwnedCase(registered, "RC-INIT-CLOSED", InternalCaseStatus.RESOLVED);

		assertThatThrownBy(() -> initiateHandler.handle(caseCode, new InitiateEvidenceUploadRequest(new EvidenceFileMetadataRequest[] {
				new EvidenceFileMetadataRequest("photo.jpg", "image/jpeg", 1024),
		})))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.CASE_CLOSED_FOR_EVIDENCE));

		assertThat(countEvidenceForCase(caseCode)).isZero();
	}

	@Test
	void initiateUpload_emptyFiles_viaHttp_returns400() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"init.empty", "init.empty@test.local"));
		String caseCode = submitOpenCase(registered.accessToken());

		mockMvc.perform(post("/api/citizen/evidences/by-case/" + caseCode + "/initiate")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"files": []}
								"""))
				.andExpect(status().isBadRequest());
	}

	private String submitOpenCase(String accessToken) {
		UUID userId = UUID.fromString(jwtDecoder.decode(accessToken).getSubject());
		TestSecurityContext.setJwt(jwtDecoder.decode(accessToken), jwtAuthenticationConverter);
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Case for evidence initiate test",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				UrgencyTestFixtures.noAnswers(),
				List.of(),
				true,
				subjectLookupKey));
		return result.caseCode();
	}

	private String insertOwnedCase(String ownerAccessToken, String caseCode, InternalCaseStatus status) {
		UUID userId = UUID.fromString(jwtDecoder.decode(ownerAccessToken).getSubject());
		String lookupKey = new StubSubjectLookupKeyDeriver().compute(userId);
		UUID caseId = UUID.randomUUID();
		Instant now = Instant.now();
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				"Initiate test case",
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
				1,
				Timestamp.from(now),
				Timestamp.from(now));
		citizenCaseLinkRepository.insert(lookupKey, caseId, now);
		return caseCode;
	}

	private String registerAndAuthenticate(String username, String email) {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(username, email));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		return registered.accessToken();
	}

	private int countEvidenceForCase(String caseCode) {
		return jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM evidence_files ef
				JOIN report_cases rc ON rc.id = ef.case_id
				WHERE rc.case_code = ?
				""",
				Integer.class,
				caseCode);
	}
}
