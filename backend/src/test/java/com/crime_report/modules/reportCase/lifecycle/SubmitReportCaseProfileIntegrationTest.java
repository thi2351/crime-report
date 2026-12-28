package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.testsupport.UrgencyTestFixtures;

import com.crime_report.modules.anonymity.docentities.repository.ReporterIdentityJpaRepository;
import com.crime_report.modules.anonymity.service.ReporterIdentityEncryptor;
import com.crime_report.modules.anonymity.service.StubReporterIdentityEncryptor;
import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SubmitReportCaseProfileIntegrationTest extends AbstractPostgresIntegrationTest {

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private ReporterIdentityJpaRepository reporterIdentityRepository;

	@Autowired
	private ReporterIdentityEncryptor activeEncryptor;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void submitStoresReporterAccountReferenceLinkedFromReportCase() {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"submit.profile.test", "submit.profile@test.local"));
		UUID userId = jwtTokenService.fromJwt(jwtDecoder.decode(registered.accessToken())).id();
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);

		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);
		String caseDescription = "Case description about the incident";
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				caseDescription,
				null,
				10.0,
				106.0,
			"12",
			"7948",
				"123 Test Street",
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
		assertThat(activeEncryptor).isInstanceOf(StubReporterIdentityEncryptor.class);
		assertThat(activeEncryptor.decrypt(identity.getEncryptedUserId(), identity.getEncryptionKeyId()))
				.isEqualTo(userId.toString());

		String persistedDescription = jdbc.queryForObject(
				"SELECT description FROM report_cases WHERE id = ?",
				String.class,
				result.caseId());
		assertThat(persistedDescription).isEqualTo(caseDescription);
		assertThat(persistedDescription).doesNotContain("Nguyễn Test");
		assertThat(persistedDescription).doesNotContain("0900111222");
		assertThat(persistedDescription).doesNotContain("submit.profile@test.local");
	}

}
