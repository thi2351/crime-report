package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.EvidenceErrors;
import com.crime_report.shared.exception.ReportCaseErrors;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenCommand;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.domain.PublicCaseStatus;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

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
import static org.hamcrest.Matchers.matchesRegex;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for the Submit Report Case API (Story 4.1 / FR-5).
 *
 * <p>All production handler + repository code is already implemented; this class supplies the
 * missing AC coverage. {@code @MockitoBean EvidenceStorageService} prevents live MinIO HTTP calls
 * while still exercising the full {@code EvidenceUploadOrchestrator} → JPA path.
 *
 * <p>A dedicated H2 database name ({@code report_case_test_submit}) is used to prevent the
 * {@code create-drop} lifecycle of this context (driven by the {@code @MockitoBean}) from
 * contaminating the shared {@code report_case_test} database used by other test classes.
 */
@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:report_case_test_submit;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class SubmitReportCaseIntegrationTest {

	/** Replaces the live MinIO-backed bean so tests never open a real HTTP connection. */
	@MockitoBean
	EvidenceStorageService storageService;

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private CrimeCategoryJpaRepository categoryRepository;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private WebApplicationContext webApplicationContext;

	private MockMvc mockMvc;

	@BeforeEach
	void setUpMockMvc() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();
	}

	// ---------------------------------------------------------------------------
	// AC1 — Happy path: 201 with required response fields + DB state
	// ---------------------------------------------------------------------------

	@Test
	void submitValidPayload_insertsCase_andReturnsCaseCode() {
		UUID userId = registerAndAuthenticate("submit.happy", "submit.happy@test.local");
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);
		UUID expectedCategoryId = categoryRepository.findByCode("SOCIAL_ORDER")
				.orElseThrow()
				.getId();

		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Witnessed a theft near the market",
				null,
				10.77,
				106.69,
			"12",
			"7948",
				"123 Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				true,
				subjectLookupKey));

		assertThat(result.caseCode()).matches("CASE-\\d{4}-[0-9A-Z]{8}");
		assertThat(result.publicStatus()).isEqualTo(PublicCaseStatus.RECEIVED);
		assertThat(result.evidenceUploadUrls()).isEmpty();

		var secondResult = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Witnessed another theft near the market",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				true,
				subjectLookupKey));
		assertThat(secondResult.caseCode()).matches("CASE-\\d{4}-[0-9A-Z]{8}");
		assertThat(secondResult.caseCode()).isNotEqualTo(result.caseCode());

		// DB: report_cases row with status NEW and linked reporter identity
		String caseStatus = jdbc.queryForObject(
				"SELECT status FROM report_cases WHERE id = ?", String.class, result.caseId());
		assertThat(caseStatus).isEqualTo("NEW");
		UUID categoryId = jdbc.queryForObject(
				"SELECT category_id FROM report_cases WHERE id = ?", UUID.class, result.caseId());
		assertThat(categoryId).isEqualTo(expectedCategoryId);

		UUID reporterIdentityId = jdbc.queryForObject(
				"SELECT reporter_identity_id FROM report_cases WHERE id = ?", UUID.class, result.caseId());
		assertThat(reporterIdentityId).isNotNull();

		java.sql.Timestamp acknowledgedAt = jdbc.queryForObject(
				"SELECT anonymity_acknowledged_at FROM report_cases WHERE id = ?",
				java.sql.Timestamp.class, result.caseId());
		assertThat(acknowledgedAt).isNotNull();

		// DB: citizen_case_links row binds the submitting citizen to the new case
		Integer linkCount = jdbc.queryForObject(
				"SELECT COUNT(*) FROM citizen_case_links WHERE subject_lookup_key = ? AND case_id = ?",
				Integer.class, subjectLookupKey, result.caseId());
		assertThat(linkCount).isEqualTo(1);

		// DB: activity events record case submission
		Integer submitEventCount = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = 'CASE_SUBMITTED'",
				Integer.class, result.caseId());
		assertThat(submitEventCount).isEqualTo(1);
		Integer newStatusEventCount = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_events
				WHERE case_id = ? AND event_type = 'STATUS_CHANGED'
				  AND payload LIKE '%"toStatus":"NEW"%'
				""",
				Integer.class, result.caseId());
		assertThat(newStatusEventCount).isGreaterThanOrEqualTo(1);

		String provinceCode = jdbc.queryForObject(
				"SELECT province_code FROM report_cases WHERE id = ?", String.class, result.caseId());
		assertThat(provinceCode).isEqualTo("12");
		String wardCode = jdbc.queryForObject(
				"SELECT ward_code FROM report_cases WHERE id = ?", String.class, result.caseId());
		assertThat(wardCode).isEqualTo("7948");
	}

	@Test
	void submitWithoutAnonymityAcknowledgment_throwsRequired() {
		registerAndAuthenticate("submit.noanon", "submit.noanon@test.local");
		int caseCountBefore = countReportCases();

		assertThatThrownBy(() -> submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Test",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				false,
				"fake-key")))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(ReportCaseErrors.ANONYMITY_ACKNOWLEDGMENT_REQUIRED));
		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	@Test
	void submitWithUnknownWardCode_throwsUnknownWardCode() {
		registerAndAuthenticate("submit.badward", "submit.badward@test.local");
		int caseCountBefore = countReportCases();

		assertThatThrownBy(() -> submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Test",
				null,
				10.77,
				106.69,
				"12",
				"99999",
				"Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				true,
				"fake-key")))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(ReportCaseErrors.UNKNOWN_WARD_CODE));
		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	@Test
	void submitWithMissingProvinceCode_throwsProvinceCodeRequired() {
		registerAndAuthenticate("submit.noprov", "submit.noprov@test.local");
		int caseCountBefore = countReportCases();

		assertThatThrownBy(() -> submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Test",
				null,
				10.77,
				106.69,
				" ",
				"7948",
				"Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				true,
				"fake-key")))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(ReportCaseErrors.PROVINCE_CODE_REQUIRED));
		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	// ---------------------------------------------------------------------------
	// AC2 — Happy path: evidence files produce presigned upload URLs
	// ---------------------------------------------------------------------------

	@Test
	void submitWithEvidenceFiles_returnsPresignedUrls() {
		when(storageService.buildStorageKey(any(), any(), anyString())).thenReturn("cases/fake/key");
		when(storageService.bucket()).thenReturn("evidence");
		when(storageService.createPresignedPutUrl(anyString(), any(), anyInt(), any()))
				.thenReturn("https://minio.test/fake-upload-url");

		UUID userId = registerAndAuthenticate("submit.evidence", "submit.evidence@test.local");
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Incident with photographic evidence",
				null,
				10.77,
				106.69,
			"12",
			"7948",
				"123 Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(new SubmitReportCaseCommand.EvidenceFileMetadata("photo.jpg", "image/jpeg", 102400L)),
				true,
				subjectLookupKey));

		assertThat(result.evidenceUploadUrls()).hasSize(1);
		assertThat(result.evidenceUploadUrls().get(0).uploadUrl())
				.isEqualTo("https://minio.test/fake-upload-url");
		assertThat(result.evidenceUploadUrls().get(0).friendlyEvidenceId()).isNotBlank();

		// DB: evidence_files row persisted with PendingUpload status
		String uploadStatus = jdbc.queryForObject(
				"SELECT upload_status FROM evidence_files WHERE case_id = ?",
				String.class, result.caseId());
		assertThat(uploadStatus).isEqualTo("PendingUpload");

		String mimeType = jdbc.queryForObject(
				"SELECT mime_type FROM evidence_files WHERE case_id = ?",
				String.class, result.caseId());
		assertThat(mimeType).isEqualTo("image/jpeg");
	}

	@Test
	void submitWithThreeEvidenceFiles_returnsThreePresignedUrls() {
		when(storageService.buildStorageKey(any(), any(), anyString()))
				.thenAnswer(inv -> "cases/" + inv.getArgument(0) + "/" + inv.getArgument(1) + "_" + inv.getArgument(2));
		when(storageService.bucket()).thenReturn("evidence");
		when(storageService.createPresignedPutUrl(anyString(), any(), anyInt(), any()))
				.thenAnswer(inv -> "https://storage.test/upload/" + inv.getArgument(0));

		UUID userId = registerAndAuthenticate("submit.multi", "submit.multi@test.local");
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Incident with three attachments",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(
						new SubmitReportCaseCommand.EvidenceFileMetadata("a.jpg", "image/jpeg", 1024),
						new SubmitReportCaseCommand.EvidenceFileMetadata("b.mp4", "video/mp4", 2048),
						new SubmitReportCaseCommand.EvidenceFileMetadata("c.pdf", "application/pdf", 4096)),
				true,
				subjectLookupKey));

		assertThat(result.evidenceUploadUrls()).hasSize(3);
		assertThat(result.evidenceUploadUrls())
				.extracting(SubmitReportCaseResult.EvidenceUploadUrl::friendlyEvidenceId)
				.doesNotHaveDuplicates();

		Integer evidenceCount = jdbc.queryForObject(
				"SELECT COUNT(*) FROM evidence_files WHERE case_id = ? AND upload_status = 'PendingUpload'",
				Integer.class,
				result.caseId());
		assertThat(evidenceCount).isEqualTo(3);

		Integer sameUploader = jdbc.queryForObject(
				"SELECT COUNT(DISTINCT uploaded_by_user_id) FROM evidence_files WHERE case_id = ?",
				Integer.class,
				result.caseId());
		assertThat(sameUploader).isEqualTo(1);
	}

	@Test
	void submitWithOversizedEvidenceFile_rollsBackCaseInsert() {
		int caseCountBefore = countReportCases();
		int evidenceCountBefore = countPendingEvidence();
		UUID userId = registerAndAuthenticate("submit.oversize", "submit.oversize@test.local");
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		assertThatThrownBy(() -> submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Oversized attachment",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(new SubmitReportCaseCommand.EvidenceFileMetadata(
						"huge.mp4", "video/mp4", 110_000_000L)),
				true,
				subjectLookupKey)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_FILE_TOO_LARGE));

		assertThat(countReportCases()).isEqualTo(caseCountBefore);
		assertThat(countPendingEvidence()).isEqualTo(evidenceCountBefore);
	}

	// ---------------------------------------------------------------------------
	// AC3 — Unauthenticated caller is rejected before handler body executes
	// ---------------------------------------------------------------------------

	@Test
	void submitWithoutAuthentication_throwsAuthenticationException() {
		int caseCountBefore = countReportCases();
		// SecurityContextClearExtension (via @IntegrationTest) guarantees an empty context.
		// Spring Security 6 throws AuthenticationCredentialsNotFoundException (a subtype of
		// AuthenticationException) when no principal is present — distinct from
		// AccessDeniedException (wrong authority on an authenticated caller).
		assertThatThrownBy(() -> submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Unauthenticated submit attempt",
				null,
				10.77,
				106.69,
			"12",
			"7948",
				"123 Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				true,
				"fake-lookup-key")))
				.isInstanceOf(AuthenticationException.class);
		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	// ---------------------------------------------------------------------------
	// AC1 — Happy path via HTTP POST (controller + @Valid + security wiring)
	// ---------------------------------------------------------------------------

	@Test
	void submitValidPayload_viaHttp_returns201WithCaseCodeAndStatus() throws Exception {
		int caseCountBefore = countReportCases();
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"submit.http.happy", "submit.http.happy@test.local"));

		mockMvc.perform(post("/api/citizen/report-cases")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content(validSubmitJson()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.caseCode").value(matchesRegex("CASE-\\d{4}-[0-9A-Z]{8}")))
				.andExpect(jsonPath("$.publicStatus").value("RECEIVED"))
				.andExpect(jsonPath("$.evidenceUploadUrls").isArray())
				.andExpect(jsonPath("$.evidenceUploadUrls").isEmpty());

		assertThat(countReportCases()).isEqualTo(caseCountBefore + 1);
	}

	// ---------------------------------------------------------------------------
	// AC2 — Evidence presigned URLs via HTTP POST
	// ---------------------------------------------------------------------------

	@Test
	void submitWithEvidenceFiles_viaHttp_returnsPresignedUrls() throws Exception {
		when(storageService.buildStorageKey(any(), any(), anyString())).thenReturn("cases/fake/key");
		when(storageService.bucket()).thenReturn("evidence");
		when(storageService.createPresignedPutUrl(anyString(), any(), anyInt(), any()))
				.thenReturn("https://minio.test/fake-upload-url");

		int caseCountBefore = countReportCases();
		int evidenceCountBefore = countPendingEvidence();
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"submit.http.evidence", "submit.http.evidence@test.local"));

		mockMvc.perform(post("/api/citizen/report-cases")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content(validSubmitJsonWithEvidence()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.evidenceUploadUrls").isArray())
				.andExpect(jsonPath("$.evidenceUploadUrls.length()").value(1))
				.andExpect(jsonPath("$.evidenceUploadUrls[0].friendlyEvidenceId").isNotEmpty())
				.andExpect(jsonPath("$.evidenceUploadUrls[0].uploadUrl")
						.value("https://minio.test/fake-upload-url"));

		assertThat(countReportCases()).isEqualTo(caseCountBefore + 1);
		assertThat(countPendingEvidence()).isEqualTo(evidenceCountBefore + 1);
	}

	// ---------------------------------------------------------------------------
	// AC4 — Blank required request fields produce 400 via bean validation (@Valid on controller)
	// ---------------------------------------------------------------------------

	@Test
	void submitWithoutAnonymityAcknowledgment_viaHttp_returns400() throws Exception {
		int caseCountBefore = countReportCases();
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"submit.http.noanon", "submit.http.noanon@test.local"));

		mockMvc.perform(post("/api/citizen/report-cases")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content(validSubmitJson().replace("\"anonymityAcknowledged\": true", "\"anonymityAcknowledged\": false")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("anonymityAcknowledged"))
				.andExpect(jsonPath("$.errors[0].code").value("required"));

		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	@Test
	void submitWithBlankCategoryCode_viaHttp_returns400WithoutCreatingCase() throws Exception {
		int caseCountBefore = countReportCases();
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"submit.blankcat", "submit.blankcat@test.local"));

		mockMvc.perform(post("/api/citizen/report-cases")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "categoryCode": "",
								  "description": "Missing category code",
								  "latitude": 10.77,
								  "longitude": 106.69,
								  "provinceCode": "12",
								  "wardCode": "7948",
								  "addressText": "123 Test Street",
								  "urgencyAnswers": {
								    "hasWeapon": false,
								    "isHappeningNow": false,
								    "hasInjuredPeople": false
								  },
								  "anonymityAcknowledged": true
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Bad Request"))
				.andExpect(jsonPath("$.errors[0].field").value("categoryCode"));

		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	@Test
	void submitWithBlankDescription_viaHttp_returns400WithoutCreatingCase() throws Exception {
		int caseCountBefore = countReportCases();
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"submit.blankdesc", "submit.blankdesc@test.local"));

		mockMvc.perform(post("/api/citizen/report-cases")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content(validSubmitJson().replace(
								"Witnessed a theft near the market",
								"")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("description"));

		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	@Test
	void submitWithMissingLatitude_viaHttp_returns400WithoutCreatingCase() throws Exception {
		int caseCountBefore = countReportCases();
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"submit.nolat", "submit.nolat@test.local"));

		mockMvc.perform(post("/api/citizen/report-cases")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "categoryCode": "SOCIAL_ORDER",
								  "description": "Missing latitude",
								  "longitude": 106.69,
								  "provinceCode": "12",
								  "wardCode": "7948",
								  "addressText": "123 Test Street",
								  "urgencyAnswers": {
								    "hasWeapon": false,
								    "isHappeningNow": false,
								    "hasInjuredPeople": false
								  },
								  "anonymityAcknowledged": true
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("latitude"));

		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	@Test
	void submitWithMissingUrgencyAnswers_viaHttp_returns400WithoutCreatingCase() throws Exception {
		int caseCountBefore = countReportCases();
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"submit.nourgency", "submit.nourgency@test.local"));

		mockMvc.perform(post("/api/citizen/report-cases")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "categoryCode": "SOCIAL_ORDER",
								  "description": "Missing urgency answers",
								  "latitude": 10.77,
								  "longitude": 106.69,
								  "provinceCode": "12",
								  "wardCode": "7948",
								  "addressText": "123 Test Street",
								  "anonymityAcknowledged": true
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("urgencyAnswers"));

		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	@Test
	void submitWithIncompleteProfile_viaHttp_returns400WithoutCreatingCase() throws Exception {
		int caseCountBefore = countReportCases();
		var registered = registerHandler.handle(new RegisterCitizenCommand(
				"submit.http.noprofile", "submit.http.noprofile@test.local",
				"Password123!", null, null, null));

		mockMvc.perform(post("/api/citizen/report-cases")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content(validSubmitJson()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("profile"))
				.andExpect(jsonPath("$.errors[0].code").value("incomplete"));

		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	// ---------------------------------------------------------------------------
	// AC5 — Unknown category code produces a 400 error
	// ---------------------------------------------------------------------------

	@Test
	void submitWithUnknownCategory_viaHttp_returns400WithoutCreatingCase() throws Exception {
		int caseCountBefore = countReportCases();
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"submit.http.badcat", "submit.http.badcat@test.local"));

		mockMvc.perform(post("/api/citizen/report-cases")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content(validSubmitJson().replace("SOCIAL_ORDER", "DOES_NOT_EXIST")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Bad Request"))
				.andExpect(jsonPath("$.errors[0].field").value("categoryCode"))
				.andExpect(jsonPath("$.errors[0].code").value("unknown"));

		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	@Test
	void submitWithUnknownCategory_throwsUnknownCrimeCategory() {
		registerAndAuthenticate("submit.badcat", "submit.badcat@test.local");
		int caseCountBefore = countReportCases();

		assertThatThrownBy(() -> submitHandler.handle(new SubmitReportCaseCommand(
				"DOES_NOT_EXIST",
				"Test",
				null,
				10.77,
				106.69,
			"12",
			"7948",
				"Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				true,
				"fake-key")))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(ReportCaseErrors.UNKNOWN_CRIME_CATEGORY));
		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	// ---------------------------------------------------------------------------
	// AC6 — Inactive category code produces the same 400 error
	// ---------------------------------------------------------------------------

	@Test
	void submitWithInactiveCategory_throwsUnknownCrimeCategory() {
		registerAndAuthenticate("submit.inactivecat", "submit.inactivecat@test.local");
		int caseCountBefore = countReportCases();

		CrimeCategoryEntity inactive = new CrimeCategoryEntity();
		inactive.setId(UUID.randomUUID());
		inactive.setCode("INACTIVE_TEST_CAT");
		inactive.setName("Inactive Test Category");
		inactive.setDefaultUrgencyLevel("LOW");
		inactive.setDefaultDepartmentType("DUTY");
		inactive.setActive(false);
		inactive.setCreatedAt(Instant.now());
		inactive.setUpdatedAt(Instant.now());
		categoryRepository.save(inactive);

		assertThatThrownBy(() -> submitHandler.handle(new SubmitReportCaseCommand(
				"INACTIVE_TEST_CAT",
				"Test",
				null,
				10.77,
				106.69,
			"12",
			"7948",
				"Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				true,
				"fake-key")))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(ReportCaseErrors.UNKNOWN_CRIME_CATEGORY));
		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	@Test
	void submitWithSoftDeletedCategory_throwsUnknownCrimeCategory() {
		registerAndAuthenticate("submit.deletedcat", "submit.deletedcat@test.local");
		int caseCountBefore = countReportCases();

		CrimeCategoryEntity deleted = new CrimeCategoryEntity();
		deleted.setId(UUID.randomUUID());
		deleted.setCode("DELETED_TEST_CAT");
		deleted.setName("Soft Deleted Test Category");
		deleted.setDefaultUrgencyLevel("LOW");
		deleted.setDefaultDepartmentType("DUTY");
		deleted.setActive(true);
		deleted.setCreatedAt(Instant.now());
		deleted.setUpdatedAt(Instant.now());
		deleted.setDeletedAt(Instant.now());
		categoryRepository.save(deleted);

		assertThatThrownBy(() -> submitHandler.handle(new SubmitReportCaseCommand(
				"DELETED_TEST_CAT",
				"Test",
				null,
				10.77,
				106.69,
			"12",
			"7948",
				"Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				true,
				"fake-key")))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(ReportCaseErrors.UNKNOWN_CRIME_CATEGORY));
		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	// ---------------------------------------------------------------------------
	// AC7 — Incomplete citizen profile produces a 400 error
	// ---------------------------------------------------------------------------

	@Test
	void submitWithIncompleteProfile_throwsCitizenProfileIncomplete() {
		int caseCountBefore = countReportCases();
		// Bypass CitizenTestFixtures (which always provides a full profile) to register
		// without fullName and phoneNumber — triggering CITIZEN_PROFILE_INCOMPLETE.
		var registered = registerHandler.handle(new RegisterCitizenCommand(
				"submit.noprofile", "submit.noprofile@test.local",
				"Password123!", null, null, null));
		UUID userId = jwtTokenService.fromJwt(jwtDecoder.decode(registered.accessToken())).id();
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		assertThatThrownBy(() -> submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Test submission",
				null,
				10.77,
				106.69,
			"12",
			"7948",
				"Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				true,
				subjectLookupKey)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(ReportCaseErrors.CITIZEN_PROFILE_INCOMPLETE));
		assertThat(countReportCases()).isEqualTo(caseCountBefore);
	}

	// ---------------------------------------------------------------------------
	// Helpers
	// ---------------------------------------------------------------------------

	private UUID registerAndAuthenticate(String username, String email) {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(username, email));
		var jwt = jwtDecoder.decode(registered.accessToken());
		TestSecurityContext.setJwt(jwt, jwtAuthenticationConverter);
		return jwtTokenService.fromJwt(jwt).id();
	}

	private int countReportCases() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM report_cases", Integer.class);
	}

	private int countPendingEvidence() {
		return jdbc.queryForObject(
				"SELECT COUNT(*) FROM evidence_files WHERE upload_status = 'PendingUpload'",
				Integer.class);
	}

	private static String validSubmitJson() {
		return """
				{
				  "categoryCode": "SOCIAL_ORDER",
				  "description": "Witnessed a theft near the market",
				  "latitude": 10.77,
				  "longitude": 106.69,
				  "provinceCode": "12",
				  "wardCode": "7948",
				  "addressText": "123 Test Street",
				  "urgencyAnswers": {
				    "hasWeapon": false,
				    "isHappeningNow": false,
				    "hasInjuredPeople": false
				  },
				  "evidenceFiles": [],
				  "anonymityAcknowledged": true
				}
				""";
	}

	private static String validSubmitJsonWithEvidence() {
		return """
				{
				  "categoryCode": "SOCIAL_ORDER",
				  "description": "Incident with photographic evidence",
				  "latitude": 10.77,
				  "longitude": 106.69,
				  "provinceCode": "12",
				  "wardCode": "7948",
				  "addressText": "123 Test Street",
				  "urgencyAnswers": {
				    "hasWeapon": false,
				    "isHappeningNow": false,
				    "hasInjuredPeople": false
				  },
				  "evidenceFiles": [
				    {
				      "fileName": "photo.jpg",
				      "mimeType": "image/jpeg",
				      "fileSize": 102400
				    }
				  ],
				  "anonymityAcknowledged": true
				}
				""";
	}
}
