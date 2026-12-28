package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseResult;
import com.crime_report.testsupport.UrgencyTestFixtures;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.webmodels.AuthResponse;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseHandler;
import com.crime_report.modules.reportCase.lifecycle.GetCitizenReportCaseDetailQueryHandler;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@TestPropertySource(properties = {
		"spring.datasource.url=jdbc:h2:mem:report_case_test_cancel_evidence;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"app.evidence.storage.mode=local",
		"app.evidence.storage.local.public-base-url=http://localhost:8080"
})
class CancelCitizenEvidenceUploadIntegrationTest {

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private GetCitizenReportCaseDetailQueryHandler detailHandler;

	@Autowired
	private EvidenceStorageService storageService;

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
	void cancelAllByCaseCode_expiresAllPending() throws Exception {
		var registered = registerAndAuth("cancel.all", "cancel.all@test.local");
		var result = submitWithThreeFiles(registered, "Cancel all pending");

		mockMvc.perform(post("/api/citizen/evidences/by-case/" + result.caseCode() + "/cancel-pending-uploads")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cancelledCount").value(3));

		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		var detail = detailHandler.handle(result.caseCode());
		assertThat(detail.evidenceSummary().pendingUpload()).isZero();
		assertThat(detail.evidenceSummary().expired()).isEqualTo(3);
	}

	@Test
	void partialCancelByCaseCode_cancelsOnlyListedIds() throws Exception {
		var registered = registerAndAuth("cancel.partial", "cancel.partial@test.local");
		var result = submitWithThreeFiles(registered, "Partial cancel");
		String id1 = result.evidenceUploadUrls().get(0).friendlyEvidenceId();
		String id2 = result.evidenceUploadUrls().get(1).friendlyEvidenceId();

		mockMvc.perform(post("/api/citizen/evidences/by-case/" + result.caseCode() + "/cancel-pending-uploads")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"friendlyEvidenceIds\":[\"" + id1 + "\",\"" + id2 + "\"]}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cancelledCount").value(2));

		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		var detail = detailHandler.handle(result.caseCode());
		assertThat(detail.evidenceSummary().pendingUpload()).isEqualTo(1);
		assertThat(detail.evidenceSummary().expired()).isEqualTo(2);
	}

	@Test
	void perFileCancel_leavesOtherPendingRows() throws Exception {
		var registered = registerAndAuth("cancel.single", "cancel.single@test.local");
		var result = submitWithThreeFiles(registered, "Single file cancel");
		String targetId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(post("/api/citizen/evidences/" + targetId + "/cancel")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.friendlyEvidenceId").value(targetId))
				.andExpect(jsonPath("$.uploadStatus").value("Expired"));

		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		var detail = detailHandler.handle(result.caseCode());
		assertThat(detail.evidenceSummary().pendingUpload()).isEqualTo(2);
		assertThat(detail.evidenceSummary().expired()).isEqualTo(1);
	}

	@Test
	void mixedUploadThenCancelRemaining_preservesUploadedRows() throws Exception {
		var registered = registerAndAuth("cancel.mixed", "cancel.mixed@test.local");
		byte[] content = "uploaded-bytes".getBytes(StandardCharsets.UTF_8);
		var result = submitWithThreeFiles(registered, "Mixed upload cancel", content.length);

		String id1 = result.evidenceUploadUrls().get(0).friendlyEvidenceId();
		String id2 = result.evidenceUploadUrls().get(1).friendlyEvidenceId();
		String id3 = result.evidenceUploadUrls().get(2).friendlyEvidenceId();

		uploadAndConfirm(registered, id1, content);
		uploadAndConfirm(registered, id2, content);

		mockMvc.perform(post("/api/citizen/evidences/by-case/" + result.caseCode() + "/cancel-pending-uploads")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"friendlyEvidenceIds\":[\"" + id3 + "\"]}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cancelledCount").value(1));

		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		var detail = detailHandler.handle(result.caseCode());
		assertThat(detail.evidenceSummary().uploaded()).isEqualTo(2);
		assertThat(detail.evidenceSummary().pendingUpload()).isZero();
		assertThat(detail.evidenceSummary().expired()).isEqualTo(1);
	}

	@Test
	void partialCancel_skipsUnknownAndUploadedIds() throws Exception {
		var registered = registerAndAuth("cancel.skip", "cancel.skip@test.local");
		byte[] content = "bytes".getBytes(StandardCharsets.UTF_8);
		var result = submitWithThreeFiles(registered, "Skip ineligible IDs", content.length);
		String pendingId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();
		String uploadedId = result.evidenceUploadUrls().get(1).friendlyEvidenceId();
		String randomId = UUID.randomUUID().toString();

		uploadAndConfirm(registered, uploadedId, content);

		mockMvc.perform(post("/api/citizen/evidences/by-case/" + result.caseCode() + "/cancel-pending-uploads")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"friendlyEvidenceIds\":[\"" + pendingId + "\",\"" + uploadedId + "\",\"" + randomId + "\"]}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cancelledCount").value(1));

		assertThat(jdbc.queryForObject(
				"SELECT upload_status FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				uploadedId)).isEqualTo("Uploaded");
	}

	@Test
	void putThenCancel_removesStorageObject() throws Exception {
		var registered = registerAndAuth("cancel.storage", "cancel.storage@test.local");
		byte[] content = "storage-cleanup".getBytes(StandardCharsets.UTF_8);
		var result = submitWithThreeFiles(registered, "Storage cleanup", content.length);
		String evidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/citizen/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		String storageKey = jdbc.queryForObject(
				"SELECT storage_key FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				evidenceId);
		assertThat(storageService.objectExists(storageKey)).isTrue();

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/cancel")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk());

		assertThat(storageService.objectExists(storageKey)).isFalse();
		assertThat(jdbc.queryForObject(
				"SELECT upload_status FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				evidenceId)).isEqualTo("Expired");
	}

	@Test
	void cancel_nonOwnerReturnsNotFound() throws Exception {
		var owner = registerAndAuth("cancel.owner", "cancel.owner@test.local");
		var result = submitWithThreeFiles(owner, "Non-owner cancel");

		var other = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"cancel.other", "cancel.other@test.local"));

		mockMvc.perform(post("/api/citizen/evidences/by-case/" + result.caseCode() + "/cancel-pending-uploads")
						.header("Authorization", "Bearer " + other.accessToken()))
				.andExpect(status().isNotFound());

		TestSecurityContext.setJwt(jwtDecoder.decode(owner.accessToken()), jwtAuthenticationConverter);
		var detail = detailHandler.handle(result.caseCode());
		assertThat(detail.evidenceSummary().pendingUpload()).isEqualTo(3);
	}

	@Test
	void perFileCancel_rejectsUploadedEvidence() throws Exception {
		var registered = registerAndAuth("cancel.uploaded", "cancel.uploaded@test.local");
		byte[] content = "bytes".getBytes(StandardCharsets.UTF_8);
		var result = submitWithThreeFiles(registered, "Reject uploaded cancel", content.length);
		String evidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();
		uploadAndConfirm(registered, evidenceId, content);

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/cancel")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.errors[0].code").value("invalid_state"));
	}

	private AuthResponse registerAndAuth(String username, String email) {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(username, email));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		return registered;
	}

	private com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseResult submitWithThreeFiles(
			AuthResponse registered,
			String description) throws Exception {
		return submitWithThreeFiles(registered, description, 512);
	}

	private com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseResult submitWithThreeFiles(
			AuthResponse registered,
			String description,
			int fileSize) throws Exception {
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);
		return submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				description,
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				UrgencyTestFixtures.noAnswers(),
				List.of(
						new SubmitReportCaseCommand.EvidenceFileMetadata("a.jpg", "image/jpeg", fileSize),
						new SubmitReportCaseCommand.EvidenceFileMetadata("b.jpg", "image/jpeg", fileSize),
						new SubmitReportCaseCommand.EvidenceFileMetadata("c.jpg", "image/jpeg", fileSize)),
				true,
				subjectLookupKey));
	}

	private void uploadAndConfirm(AuthResponse registered, String evidenceId, byte[] content) throws Exception {
		mockMvc.perform(put("/api/citizen/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk());
	}
}
