package com.crime_report.modules.anonymity.business.command;

import com.crime_report.testsupport.UrgencyTestFixtures;

import com.crime_report.modules.anonymity.docEntities.repository.ReporterIdentityJpaRepository;
import com.crime_report.modules.anonymity.service.AesGcmReporterIdentityEncryptor;
import com.crime_report.modules.anonymity.service.ReporterIdentityEncryptor;
import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.SecurityContextClearExtension;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exercises the real AES-GCM encryptor end-to-end under the {@code test} profile by supplying a
 * DEK via {@link TestPropertySource} (which activates the conditional AES bean). Cannot reuse the
 * {@code @IntegrationTest} meta-annotation because that cannot add the DEK property.
 */
@SpringBootTest
@ActiveProfiles("test")
@ExtendWith(SecurityContextClearExtension.class)
@TestPropertySource(properties = {
		"app.anonymity.dek=WdQx2JytnIEFvRAkeCgIr1GwYiVqiI4BCukliA+LyvM=",
		"app.anonymity.key-id=dek-v1",
		// Isolated in-mem DB: this test needs a separate Spring context (extra properties), and the
		// default named H2 (DB_CLOSE_DELAY=-1) is shared across contexts — re-running the non-idempotent
		// demo seed there collides on police_units PKs. A distinct DB keeps this context self-contained.
		"spring.datasource.url=jdbc:h2:mem:report_case_test_aes;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
class AesGcmEncryptionIntegrationTest {

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private EncryptReporterIdentityHandler encryptReporterIdentityHandler;

	@Autowired
	private ReporterIdentityJpaRepository reporterIdentityRepository;

	@Autowired
	private ReporterIdentityEncryptor activeEncryptor;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void aesGcmEncryptorIsActiveWhenDekConfigured() {
		assertThat(activeEncryptor).isInstanceOf(AesGcmReporterIdentityEncryptor.class);
	}

	@Test
	void submitEncryptPathStoresAesEncryptedUserReferenceAndRoundTrips() {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"aes.encrypt.test", "aes.encrypt@test.local"));
		UUID userId = jwtTokenService.fromJwt(jwtDecoder.decode(registered.accessToken())).id();

		UUID reporterIdentityId = encryptReporterIdentityHandler.handle(
				new EncryptReporterIdentityCommand(userId));

		var identity = reporterIdentityRepository.findById(reporterIdentityId).orElseThrow();

		assertThat(identity.getEncryptionKeyId()).isEqualTo("dek-v1");
		assertThat(new String(identity.getEncryptedUserId())).doesNotStartWith("STUB:");
		assertThat(new String(identity.getEncryptedUserId())).doesNotContain(userId.toString());

		assertThat(activeEncryptor.decrypt(identity.getEncryptedUserId(), identity.getEncryptionKeyId()))
				.isEqualTo(userId.toString());
	}

	@Test
	void submitHandlerStoresAesEncryptedUserReferenceOnReportCase() {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"aes.submit.test", "aes.submit@test.local"));
		var jwt = jwtDecoder.decode(registered.accessToken());
		UUID userId = jwtTokenService.fromJwt(jwt).id();
		TestSecurityContext.setJwt(jwt, jwtAuthenticationConverter);

		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);
		String caseDescription = "AES submit path integration test";
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				caseDescription,
				null,
				10.0,
				106.0,
			"12",
			"7948",
				"456 AES Test Street",
				UrgencyTestFixtures.noAnswers(),
				List.of(),
				true,
				subjectLookupKey));

		UUID reporterIdentityId = jdbc.queryForObject(
				"SELECT reporter_identity_id FROM report_cases WHERE id = ?",
				UUID.class,
				result.caseId());
		assertThat(reporterIdentityId).isNotNull();

		var identity = reporterIdentityRepository.findById(reporterIdentityId).orElseThrow();
		assertThat(identity.getEncryptionKeyId()).isEqualTo("dek-v1");
		assertThat(new String(identity.getEncryptedUserId())).doesNotStartWith("STUB:");
		assertThat(activeEncryptor.decrypt(identity.getEncryptedUserId(), identity.getEncryptionKeyId()))
				.isEqualTo(userId.toString());

		String persistedDescription = jdbc.queryForObject(
				"SELECT description FROM report_cases WHERE id = ?",
				String.class,
				result.caseId());
		assertThat(persistedDescription).isEqualTo(caseDescription);
		assertThat(persistedDescription).doesNotContain(userId.toString());
		assertThat(persistedDescription).doesNotContain("Nguyễn Test");
	}
}
