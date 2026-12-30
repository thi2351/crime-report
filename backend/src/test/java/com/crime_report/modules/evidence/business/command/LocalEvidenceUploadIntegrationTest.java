package com.crime_report.modules.evidence.business.command;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.testsupport.UrgencyTestFixtures;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.lifecycle.SubmitReportCaseHandler;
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
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = {
		"app.evidence.storage.mode=local",
		"app.evidence.storage.local.public-base-url=http://localhost:8080"
})
class LocalEvidenceUploadIntegrationTest extends AbstractPostgresIntegrationTest {

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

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
	void submitThenPutContent_writesFileAndKeepsPendingStatus() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"local.upload", "local.upload@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		byte[] content = "local-evidence-bytes".getBytes(StandardCharsets.UTF_8);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Local storage upload smoke test",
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

		assertThat(result.evidenceUploadUrls()).hasSize(1);
		String friendlyEvidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();
		assertThat(result.evidenceUploadUrls().get(0).uploadUrl())
				.endsWith("/api/citizen/evidences/" + friendlyEvidenceId + "/content");

		mockMvc.perform(put("/api/citizen/evidences/" + friendlyEvidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		String storageKey = jdbc.queryForObject(
				"SELECT storage_key FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				friendlyEvidenceId);
		assertThat(storageService.objectExists(storageKey)).isTrue();

		String uploadStatus = jdbc.queryForObject(
				"SELECT upload_status FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				friendlyEvidenceId);
		assertThat(uploadStatus).isEqualTo("PendingUpload");
	}

	@Test
	void putContent_retryReplacesExistingFile() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"local.retry", "local.retry@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		byte[] first = "first-upload-bytes".getBytes(StandardCharsets.UTF_8);
		byte[] retry = "retry-upload-bytes".getBytes(StandardCharsets.UTF_8);
		assertThat(retry.length).isEqualTo(first.length);

		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Local storage PUT retry replace",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				UrgencyTestFixtures.noAnswers(),
				List.of(new SubmitReportCaseCommand.EvidenceFileMetadata(
						"photo.jpg", "image/jpeg", first.length)),
				true,
				subjectLookupKey));

		String friendlyEvidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/citizen/evidences/" + friendlyEvidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(first))
				.andExpect(status().isNoContent());

		mockMvc.perform(put("/api/citizen/evidences/" + friendlyEvidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(retry))
				.andExpect(status().isNoContent());

		String storageKey = jdbc.queryForObject(
				"SELECT storage_key FROM evidence_files WHERE friendly_evidence_id = ?",
				String.class,
				friendlyEvidenceId);
		var opened = storageService.openObject(storageKey);
		assertThat(opened).isPresent();
		try (var in = opened.get().inputStream()) {
			assertThat(in.readAllBytes()).isEqualTo(retry);
		}
	}

	@Test
	void uploadConfirmThenGetContent_returnsFileBytes() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"local.view", "local.view@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		byte[] content = "jpeg-image-bytes".getBytes(StandardCharsets.UTF_8);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Local storage view smoke test",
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

		String friendlyEvidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();

		mockMvc.perform(put("/api/citizen/evidences/" + friendlyEvidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/citizen/evidences/" + friendlyEvidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/citizen/evidences/" + friendlyEvidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_JPEG))
				.andExpect(content().bytes(content));
	}
}
