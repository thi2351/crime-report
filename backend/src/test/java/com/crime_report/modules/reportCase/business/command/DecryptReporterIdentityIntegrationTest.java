package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.anonymity.business.command.EncryptReporterIdentityCommand;
import com.crime_report.modules.anonymity.business.command.EncryptReporterIdentityHandler;
import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.domain.CitizenContactProfile;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.reportCase.docEntities.repository.ReporterIdentityAccessLogJpaRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.ReporterIdentityAccessLogWriter;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class DecryptReporterIdentityIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final String CLIENT_IP = "203.0.113.7";
	private static final String REASON = "Need to contact the reporter";

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private EncryptReporterIdentityHandler encryptReporterIdentityHandler;

	@Autowired
	private DecryptReporterIdentityHandler decryptReporterIdentityHandler;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private ReporterIdentityAccessLogJpaRepository accessLogRepository;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void authorizedInJurisdictionDecryptReturnsCurrentContactAndAuditsSuccess() {
		UUID citizenId = registerCitizen("decrypt.success", "decrypt.success@test.local");
		UUID reporterIdentityId = encryptReporterIdentityHandler.handle(new EncryptReporterIdentityCommand(citizenId));
		UUID caseId = insertCaseWithReporter("RC-DEC-OK", "12", "7948", reporterIdentityId);

		// investigator.demo: INVESTIGATOR (has reporter_identity:decrypt) + WARD 79/760 → in jurisdiction.
		UUID actorId = authenticate("investigator.demo");

		CitizenContactProfile contact = decryptReporterIdentityHandler.handle(
				new DecryptReporterIdentityCommand(caseId, REASON, CLIENT_IP));

		assertThat(contact.fullName()).isEqualTo("Nguyễn Test");
		assertThat(contact.phoneNumber()).isEqualTo("0900111222");
		assertThat(contact.email()).isEqualTo("decrypt.success@test.local");
		assertThat(contact.address()).isEqualTo("123 Test Street");

		var logs = accessLogRepository.findByCaseId(caseId);
		assertThat(logs).hasSize(1);
		var row = logs.get(0);
		assertThat(row.getOutcome()).isEqualTo(ReporterIdentityAccessLogWriter.OUTCOME_SUCCESS);
		assertThat(row.getActorUserId()).isEqualTo(actorId);
		assertThat(row.getReporterIdentityId()).isEqualTo(reporterIdentityId);
		assertThat(row.getReason()).isEqualTo(REASON);
		assertThat(row.getClientIp()).isEqualTo(CLIENT_IP);
		assertThat(row.getCreatedAt()).isNotNull();
	}

	@Test
	void outOfJurisdictionDecryptIsForbiddenAndAuditsDeniedDurablyAcrossRollback() {
		UUID citizenId = registerCitizen("decrypt.denied", "decrypt.denied@test.local");
		UUID reporterIdentityId = encryptReporterIdentityHandler.handle(new EncryptReporterIdentityCommand(citizenId));
		// Province 01 is outside investigator.demo's ward 79/760 jurisdiction.
		UUID caseId = insertCaseWithReporter("RC-DEC-DENY", "01", "001", reporterIdentityId);

		UUID actorId = authenticate("investigator.demo");

		assertThatThrownBy(() -> decryptReporterIdentityHandler.handle(
				new DecryptReporterIdentityCommand(caseId, REASON, CLIENT_IP)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.FORBIDDEN.value()));

		// REQUIRES_NEW guarantees the DENIED row survives the rolled-back request transaction.
		var logs = accessLogRepository.findByCaseId(caseId);
		assertThat(logs).hasSize(1);
		var row = logs.get(0);
		assertThat(row.getOutcome()).isEqualTo(ReporterIdentityAccessLogWriter.OUTCOME_DENIED);
		assertThat(row.getActorUserId()).isEqualTo(actorId);
		assertThat(row.getReason()).isEqualTo(REASON);
		assertThat(row.getClientIp()).isEqualTo(CLIENT_IP);
	}

	@Test
	void callerWithoutDecryptAuthorityIsRejectedByMethodSecurity() {
		UUID citizenId = registerCitizen("decrypt.forbidden", "decrypt.forbidden@test.local");
		UUID reporterIdentityId = encryptReporterIdentityHandler.handle(new EncryptReporterIdentityCommand(citizenId));
		UUID caseId = insertCaseWithReporter("RC-DEC-NOAUTH", "12", "7948", reporterIdentityId);

		// officer.demo: DUTY_OFFICER — has report_case:read but NOT reporter_identity:decrypt.
		authenticate("officer.demo");

		assertThatThrownBy(() -> decryptReporterIdentityHandler.handle(
				new DecryptReporterIdentityCommand(caseId, REASON, CLIENT_IP)))
				.isInstanceOf(AccessDeniedException.class);
	}

	private UUID registerCitizen(String username, String email) {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(username, email));
		return jwtTokenService.fromJwt(jwtDecoder.decode(registered.accessToken())).id();
	}

	private UUID authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		var jwt = jwtDecoder.decode(login.accessToken());
		TestSecurityContext.setJwt(jwt, jwtAuthenticationConverter);
		return jwtTokenService.fromJwt(jwt).id();
	}

	private UUID insertCaseWithReporter(String caseCode, String provinceCode, String wardCode, UUID reporterIdentityId) {
		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    reporter_identity_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				"Decrypt audit test case",
				Timestamp.from(now),
				Timestamp.from(now),
				InternalCaseStatus.NEW.name(),
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				provinceCode,
				wardCode,
				"Test address",
				reporterIdentityId,
				1,
				Timestamp.from(now),
				Timestamp.from(now));
		return caseId;
	}
}
