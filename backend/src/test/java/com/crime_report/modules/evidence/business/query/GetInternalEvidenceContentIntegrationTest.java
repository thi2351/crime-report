package com.crime_report.modules.evidence.business.query;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@TestPropertySource(properties = {
		"spring.datasource.url=jdbc:h2:mem:internal_evidence_view;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"app.evidence.storage.mode=local",
		"app.evidence.storage.local.public-base-url=http://localhost:8080"
})
class GetInternalEvidenceContentIntegrationTest {

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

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
	void setUpMockMvc() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();
	}

	@Test
	void officerInJurisdictionViewsUploadedEvidenceContent() throws Exception {
		String evidenceId = uploadConfirmedCitizenEvidence("12", "7948");
		String officerToken = loginHandler.handle(new LoginCommand("officer.demo", "Password123!")).accessToken();

		mockMvc.perform(get("/api/internal/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + officerToken))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_JPEG))
				.andExpect(content().bytes("jpeg-image-bytes".getBytes(StandardCharsets.UTF_8)));
	}

	@Test
	void officerOutOfJurisdictionCannotViewEvidenceContent() throws Exception {
		String evidenceId = uploadConfirmedCitizenEvidence("11", "267");
		String officerToken = loginHandler.handle(new LoginCommand("officer.demo", "Password123!")).accessToken();

		mockMvc.perform(get("/api/internal/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + officerToken))
				.andExpect(status().isForbidden());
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
				subjectLookupKey));

		String evidenceId = result.evidenceUploadUrls().get(0).evidenceId();

		mockMvc.perform(put("/api/citizen/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		String officerToken = loginHandler.handle(new LoginCommand("officer.demo", "Password123!")).accessToken();

		mockMvc.perform(get("/api/internal/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + officerToken))
				.andExpect(status().isForbidden());
	}

	private String uploadConfirmedCitizenEvidence(String provinceCode, String wardCode) throws Exception {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"internal.view." + provinceCode + wardCode,
				"internal.view." + provinceCode + wardCode + "@test.local"));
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
				subjectLookupKey));

		String evidenceId = result.evidenceUploadUrls().get(0).evidenceId();

		mockMvc.perform(put("/api/citizen/evidences/" + evidenceId + "/content")
						.header("Authorization", "Bearer " + registered.accessToken())
						.contentType(MediaType.IMAGE_JPEG)
						.content(content))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/citizen/evidences/" + evidenceId + "/confirm-upload")
						.header("Authorization", "Bearer " + registered.accessToken()))
				.andExpect(status().isOk());

		return evidenceId;
	}
}
