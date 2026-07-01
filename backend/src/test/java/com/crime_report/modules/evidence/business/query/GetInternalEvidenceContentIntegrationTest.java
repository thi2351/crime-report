package com.crime_report.modules.evidence.business.query;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.evidence.business.command.UploadEvidenceContentHandler;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;

@IntegrationTest
@TestPropertySource(properties = {
		"spring.datasource.url=jdbc:h2:mem:internal_evidence_view_isolated;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"app.evidence.storage.mode=local",
		"app.evidence.storage.local.public-base-url=http://localhost:8080"
})
class GetInternalEvidenceContentIntegrationTest {

	private static final Path EVIDENCE_STORAGE_BASE = Path.of("target", "test-output", "internal-evidence-content");

	@DynamicPropertySource
	static void configureEvidenceStorage(DynamicPropertyRegistry registry) throws Exception {
		Files.createDirectories(EVIDENCE_STORAGE_BASE);
		registry.add(
				"app.evidence.storage.local.base-path",
				() -> EVIDENCE_STORAGE_BASE.toAbsolutePath().toString());
	}

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private UploadEvidenceContentHandler uploadContentHandler;

	@Autowired
	private GetEvidenceContentHandler getContentHandler;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private WebApplicationContext webApplicationContext;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() throws Exception {
		if (Files.exists(EVIDENCE_STORAGE_BASE)) {
			try (Stream<Path> paths = Files.walk(EVIDENCE_STORAGE_BASE)) {
				paths.sorted(Comparator.reverseOrder())
						.filter(path -> !path.equals(EVIDENCE_STORAGE_BASE))
						.forEach(path -> {
							try {
								Files.deleteIfExists(path);
							} catch (Exception ignored) {
								// best-effort cleanup between tests
							}
						});
			}
		}
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();
	}

	@Test
	void officerInJurisdictionViewsUploadedEvidenceContent() throws Exception {
		byte[] expected = "jpeg-image-bytes".getBytes(StandardCharsets.UTF_8);
		String evidenceId = uploadConfirmedCitizenEvidence("12", "7948");
		authenticateOfficer();

		var result = getContentHandler.handle(evidenceId);

		assertThat(result.mimeType()).isEqualTo("image/jpeg");
		try (var input = result.content().inputStream()) {
			assertThat(input.readAllBytes()).isEqualTo(expected);
		}
	}

	@Test
	void officerOutOfJurisdictionCannotViewEvidenceContent() throws Exception {
		String evidenceId = uploadConfirmedCitizenEvidence("11", "267");
		String officerToken = loginHandler.handle(new LoginCommand("officer.demo", "Password123!")).accessToken();

		mockMvc.perform(get("/api/internal/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + officerToken))
				.andExpect(status().isNotFound());
	}

	@Test
	void pendingUploadIsNotViewableByOfficer() throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"internal.pending", "internal.pending@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		byte[] content = "jpeg-image-bytes".getBytes(StandardCharsets.UTF_8);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Pending upload view test",
				null,
				10.77,
				106.69,
				"12",
				"7948",
				"123 Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(new SubmitReportCaseCommand.EvidenceFileMetadata(
						"photo.jpg", "image/jpeg", content.length)),
				true,
				subjectLookupKey));

		String evidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();

		uploadEvidenceContent(evidenceId, content, registered.accessToken());

		String officerToken = loginHandler.handle(new LoginCommand("officer.demo", "Password123!")).accessToken();

		mockMvc.perform(get("/api/internal/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + officerToken))
				.andExpect(status().isForbidden());
	}

	private String uploadConfirmedCitizenEvidence(String provinceCode, String wardCode) throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"internal.view." + provinceCode + wardCode + "." + suffix,
				"internal.view." + provinceCode + wardCode + "." + suffix + "@test.local"));
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);
		UUID userId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);

		byte[] content = "jpeg-image-bytes".getBytes(StandardCharsets.UTF_8);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				"Internal officer view smoke test",
				null,
				10.77,
				106.69,
				provinceCode,
				wardCode,
				"123 Test Street",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(new SubmitReportCaseCommand.EvidenceFileMetadata(
						"photo.jpg", "image/jpeg", content.length)),
				true,
				subjectLookupKey));

		String evidenceId = result.evidenceUploadUrls().get(0).friendlyEvidenceId();

		uploadEvidenceContent(evidenceId, content, registered.accessToken());

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk());

		return evidenceId;
	}

	private void authenticateOfficer() {
		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private void uploadEvidenceContent(String evidenceId, byte[] content, String accessToken) throws Exception {
		TestSecurityContext.setJwt(
				jwtDecoder.decode(accessToken),
				jwtAuthenticationConverter);
		uploadContentHandler.handleCitizen(
				evidenceId,
				new ByteArrayInputStream(content),
				content.length);
	}
}
