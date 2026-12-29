package com.crime_report.modules.evidence.business.command;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.testsupport.UrgencyTestFixtures;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.evidence.webmodels.InitiateEvidenceUploadRequest;
import com.crime_report.modules.evidence.webmodels.EvidenceFileMetadataRequest;
import com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseHandler;
import com.crime_report.modules.reportCase.lifecycle.GetCitizenReportCaseDetailQueryHandler;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.TestSecurityContext;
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

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = {
		"app.evidence.storage.mode=local",
		"app.evidence.storage.local.public-base-url=http://localhost:8080"
})
class ConfirmEvidenceUploadIntegrationTest extends AbstractPostgresIntegrationTest {

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private InitiateCitizenEvidenceUploadHandler initiateHandler;

	@Autowired
	private ConfirmEvidenceUploadHandler confirmHandler;

	@Autowired
	private GetCitizenReportCaseDetailQueryHandler detailHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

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

	@Test
	void submitPutConfirm_marksUploadedWithTimestamps() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"confirm.happy", "confirm.happy@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		byte[] content = "confirm-test-bytes".getBytes(StandardCharsets.UTF_8);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Confirm upload happy path",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				UrgencyTestFixtures.noAnswers(),
				List.of(new SubmitReportCaseCommand.EvidenceFileMetadata(
						"photo.jpg", "image/jpeg", content.length)),
				true,
				subjectLookupKey));

		String evidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/citizen/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		Instant beforeConfirm = Instant.now();
		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.friendlyEvidenceId").value(evidenceId))
				.andExpect(jsonPath("$.uploadStatus").value("Uploaded"))
				.andExpect(jsonPath("$.uploadedAt").exists());

		var row = jdbc.queryForMap(
				"""
				SELECT upload_status, confirmed_at, uploaded_at, updated_at
				FROM evidence_files WHERE friendly_evidence_id = ?
				""",
				evidenceId);
		assertThat(row.get("upload_status")).isEqualTo("Uploaded");
		assertThat(row.get("confirmed_at")).isNotNull();
		assertThat(row.get("uploaded_at")).isNotNull();
		Instant confirmedAt = toInstant(row.get("confirmed_at"));
		assertThat(confirmedAt).isAfterOrEqualTo(beforeConfirm.minusSeconds(2));
	}

	@Test
	void confirmWithoutPut_returns400() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"confirm.missing", "confirm.missing@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Confirm without PUT",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				UrgencyTestFixtures.noAnswers(),
				List.of(new SubmitReportCaseCommand.EvidenceFileMetadata(
						"photo.jpg", "image/jpeg", 512)),
				true,
				subjectLookupKey));

		String evidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("evidence"))
				.andExpect(jsonPath("$.errors[0].code").value("object_missing"));

		String uploadStatus = jdbc.queryForObject(
				"SELECT upload_status FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				evidenceId);
		assertThat(uploadStatus).isEqualTo("PendingUpload");
	}

	@Test
	void doubleConfirm_isIdempotent() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"confirm.idempotent", "confirm.idempotent@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		byte[] content = "idempotent".getBytes(StandardCharsets.UTF_8);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Double confirm test",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				UrgencyTestFixtures.noAnswers(),
				List.of(new SubmitReportCaseCommand.EvidenceFileMetadata(
						"photo.jpg", "image/jpeg", content.length)),
				true,
				subjectLookupKey));

		String evidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/citizen/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk());

		Instant firstConfirmedAt = toInstant(jdbc.queryForObject(
				"SELECT confirmed_at FROM evidence_files WHERE friendly_evidence_id = ?",
				Object.class,
				evidenceId));

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.uploadStatus").value("Uploaded"));

		Instant secondConfirmedAt = toInstant(jdbc.queryForObject(
				"SELECT confirmed_at FROM evidence_files WHERE friendly_evidence_id = ?",
				Object.class,
				evidenceId));

		assertThat(secondConfirmedAt).isEqualTo(firstConfirmedAt);
		assertThat(jdbc.queryForObject(
				"SELECT upload_status FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				evidenceId)).isEqualTo("Uploaded");
	}

	@Test
	void confirm_rejectsMimeMismatch() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"confirm.mime", "confirm.mime@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		byte[] content = "mime-mismatch-bytes".getBytes(StandardCharsets.UTF_8);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Confirm MIME mismatch",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				UrgencyTestFixtures.noAnswers(),
				List.of(new SubmitReportCaseCommand.EvidenceFileMetadata(
						"photo.jpg", "image/jpeg", content.length)),
				true,
				subjectLookupKey));

		String evidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/citizen/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_PDF)
						.content(content))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("evidence"))
				.andExpect(jsonPath("$.errors[0].code").value("mime_mismatch"));

		assertThat(jdbc.queryForObject(
				"SELECT upload_status FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				evidenceId)).isEqualTo("PendingUpload");
	}

	@Test
	void confirm_nonOwnerReturnsNotFound() throws Exception {
		var owner = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"confirm.owner", "confirm.owner@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(owner.accessToken()), jwtAuthenticationConverter);
		UUID ownerId = UUID.fromString(jwtDecoder.decode(owner.accessToken()).getSubject());
		String ownerLookupKey = new StubSubjectLookupKeyDeriver().compute(ownerId);

		byte[] content = "owner-bytes".getBytes(StandardCharsets.UTF_8);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Non-owner confirm test",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				UrgencyTestFixtures.noAnswers(),
				List.of(new SubmitReportCaseCommand.EvidenceFileMetadata(
						"photo.jpg", "image/jpeg", content.length)),
				true,
				ownerLookupKey));

		String evidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();
		String caseCode = result.caseCode();

		mockMvc.perform(put("/api/citizen/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + owner.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		var other = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"confirm.other", "confirm.other@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(other.accessToken()), jwtAuthenticationConverter);

		assertThatThrownBy(() -> confirmHandler.handle(new ConfirmEvidenceUploadCommand(evidenceId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value()).isEqualTo(404));

		assertThat(jdbc.queryForObject(
				"SELECT upload_status FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				evidenceId)).isEqualTo("PendingUpload");

		TestSecurityContext.setJwt(jwtDecoder.decode(owner.accessToken()), jwtAuthenticationConverter);
		var detail = detailHandler.handle(caseCode);
		assertThat(detail.evidenceSummary().uploaded()).isZero();
		assertThat(detail.evidenceSummary().pendingUpload()).isEqualTo(1);
	}

	@Test
	void confirmThenDetail_reflectsUploadedEvidence() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"confirm.detail", "confirm.detail@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		byte[] content = "detail-test".getBytes(StandardCharsets.UTF_8);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Detail after confirm",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				UrgencyTestFixtures.noAnswers(),
				List.of(new SubmitReportCaseCommand.EvidenceFileMetadata(
						"photo.jpg", "image/jpeg", content.length)),
				true,
				subjectLookupKey));

		String evidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();
		String caseCode = result.caseCode();

		mockMvc.perform(put("/api/citizen/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk());

		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		var detail = detailHandler.handle(caseCode);
		assertThat(detail.evidenceSummary().uploaded()).isEqualTo(1);
		assertThat(detail.evidenceSummary().pendingUpload()).isZero();
		assertThat(detail.evidence()).hasSize(1);
		assertThat(detail.evidence().get(0).uploadStatus()).isEqualTo("Uploaded");
		assertThat(detail.evidence().get(0).uploadExpiresAt()).isNull();
	}

	@Test
	void appendConfirm_recordsEvidenceAddedEvent() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"confirm.event", "confirm.event@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		byte[] content = "append-event".getBytes(StandardCharsets.UTF_8);
		var submitted = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Append confirm event test",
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

		var initiate = initiateHandler.handle(submitted.caseCode(), new InitiateEvidenceUploadRequest(
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("extra.jpg", "image/jpeg", content.length),
				}));
		String evidenceId = initiate.uploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/citizen/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk());

		UUID caseId = jdbc.queryForObject(
				"SELECT id FROM report_cases WHERE case_code = ?",
				UUID.class,
				submitted.caseCode());
		Integer eventCount = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = 'EVIDENCE_ADDED'",
				Integer.class,
				caseId);
		assertThat(eventCount).isEqualTo(1);
	}

	@Test
	void confirmOnClosedCase_returnsBadRequest() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"confirm.closed", "confirm.closed@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		byte[] content = "closed-case".getBytes(StandardCharsets.UTF_8);
		var submitted = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Confirm on closed case",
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

		var initiate = initiateHandler.handle(submitted.caseCode(), new InitiateEvidenceUploadRequest(
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("late.jpg", "image/jpeg", content.length),
				}));
		String evidenceId = initiate.uploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/citizen/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		UUID caseId = jdbc.queryForObject(
				"SELECT id FROM report_cases WHERE case_code = ?",
				UUID.class,
				submitted.caseCode());
		jdbc.update("UPDATE report_cases SET status = ? WHERE id = ?", InternalCaseStatus.RESOLVED.name(), caseId);

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isBadRequest());

		assertThat(jdbc.queryForObject(
				"SELECT upload_status FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				evidenceId)).isEqualTo("PendingUpload");
	}

	private static Instant toInstant(Object value) {
		if (value == null) {
			return null;
		}
		if (value instanceof Instant instant) {
			return instant;
		}
		if (value instanceof Timestamp timestamp) {
			return timestamp.toInstant();
		}
		if (value instanceof java.time.OffsetDateTime offsetDateTime) {
			return offsetDateTime.toInstant();
		}
		throw new IllegalArgumentException("Unsupported temporal type: " + value.getClass());
	}
}
