package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.QueuedCaseTestFixtures;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class ClaimCaseIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID OFFICER_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID OFFICER_DEMO2 = UUID.fromString("b0000001-0000-4000-8000-000000000008");
	private static final UUID INVESTIGATOR_CYBER = UUID.fromString("b0000001-0000-4000-8000-000000000018");
	private static final UUID OFFICER_W524 = UUID.fromString("b0000001-0000-4000-8000-00000000000a");
	private static final UUID COMMANDER_WARD = UUID.fromString("b0000001-0000-4000-8000-000000000004");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_PA05 = UUID.fromString("f0000001-0000-4000-8000-000000000006");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private ClaimCaseHandler claimHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void cleanClaimData() {
		jdbc.update("""
				DELETE FROM case_assignments WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-CLAIM-%'
				)
				""");
		jdbc.update("""
				DELETE FROM case_events WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-CLAIM-%'
				)
				""");
		jdbc.update("DELETE FROM report_cases WHERE case_code LIKE 'RC-CLAIM-%'");
	}

	@AfterEach
	void restoreInvestigatorDutyShifts() {
		jdbc.update(
				"""
				UPDATE duty_shifts
				SET ends_at = ?
				WHERE user_id = ? AND unit_id = ? AND role_on_duty = 'INVESTIGATOR'
				""",
				Timestamp.from(Instant.parse("2027-01-01T00:00:00Z")),
				INVESTIGATOR_CYBER,
				UNIT_PA05);
	}

	@Test
	void onDutyClaimSuccess() {
		UUID caseId = insertQueuedCase("RC-CLAIM-OK");
		authenticate("officer.demo");

		var detail = claimHandler.handle(new ClaimCaseCommand(caseId));

		assertThat(detail.status()).isEqualTo(InternalCaseStatus.VERIFYING.name());
		assertThat(loadOfficerId(caseId)).isEqualTo(OFFICER_DEMO);
		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.VERIFYING.name());
		assertThat(primaryAssignmentExists(caseId, OFFICER_DEMO)).isTrue();
		assertThat(eventCount(caseId, "CASE_CLAIMED")).isEqualTo(1L);
		String claimPayload = jdbc.queryForObject(
				"SELECT payload FROM case_events WHERE case_id = ? AND event_type = 'CASE_CLAIMED'",
				String.class,
				caseId);
		assertThat(claimPayload).contains("\"unitId\":");
		assertThat(eventCount(caseId, "STATUS_CHANGED")).isGreaterThanOrEqualTo(1L);
	}

	@Test
	void secondClaimReturns409() {
		UUID caseId = insertQueuedCase("RC-CLAIM-409");
		authenticate("officer.demo");
		claimHandler.handle(new ClaimCaseCommand(caseId));

		authenticate("officer.demo2");
		assertThatThrownBy(() -> claimHandler.handle(new ClaimCaseCommand(caseId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void concurrentClaimsOnlyOneSucceeds() throws Exception {
		UUID caseId = insertQueuedCase("RC-CLAIM-CONCURRENT");
		ExecutorService pool = Executors.newFixedThreadPool(2);
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		AtomicInteger successes = new AtomicInteger();
		AtomicInteger conflicts = new AtomicInteger();
		List<Throwable> errors = new CopyOnWriteArrayList<>();

		for (String username : List.of("officer.demo", "officer.demo2")) {
			pool.submit(() -> {
				try {
					var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
					TestSecurityContext.setJwt(
							jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
					ready.countDown();
					start.await();
					claimHandler.handle(new ClaimCaseCommand(caseId));
					successes.incrementAndGet();
				}
				catch (ValidatorException ex) {
					if (HttpStatus.CONFLICT.equals(ex.getHttpCode())) {
						conflicts.incrementAndGet();
					}
					else {
						errors.add(ex);
					}
				}
				catch (Exception ex) {
					errors.add(ex);
				}
				finally {
					TestSecurityContext.clear();
				}
			});
		}

		assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
		start.countDown();
		pool.shutdown();
		assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

		assertThat(errors).isEmpty();
		assertThat(successes.get()).isEqualTo(1);
		assertThat(conflicts.get()).isEqualTo(1);
		assertThat(loadOfficerId(caseId)).isNotNull();
	}

	@Test
	void investigatorClaimSuccessAtPa05() {
		UUID caseId = insertInvestigationQueueCase("RC-CLAIM-INV");
		authenticate("investigator.p12.cyber");

		var detail = claimHandler.handle(new ClaimCaseCommand(caseId));

		assertThat(detail.status()).isEqualTo(InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name());
		assertThat(loadOfficerId(caseId)).isEqualTo(INVESTIGATOR_CYBER);
		assertThat(loadCaseStatus(caseId)).isEqualTo(InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name());
		assertThat(primaryAssignmentExists(caseId, INVESTIGATOR_CYBER)).isTrue();
		assertThat(eventCount(caseId, "CASE_CLAIMED")).isEqualTo(1L);
		assertThat(eventCount(caseId, "STATUS_CHANGED")).isZero();
	}

	@Test
	void investigatorOffDutyClaimDenied() {
		UUID caseId = insertInvestigationQueueCase("RC-CLAIM-INVOFF");
		jdbc.update(
				"UPDATE duty_shifts SET ends_at = ? WHERE user_id = ?",
				Timestamp.from(Instant.parse("2020-01-01T00:00:00Z")),
				INVESTIGATOR_CYBER);
		authenticate("investigator.p12.cyber");

		assertThatThrownBy(() -> claimHandler.handle(new ClaimCaseCommand(caseId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void investigatorSecondClaimReturns409() {
		UUID caseId = insertInvestigationQueueCase("RC-CLAIM-INV409");
		authenticate("investigator.p12.cyber");
		claimHandler.handle(new ClaimCaseCommand(caseId));

		assertThatThrownBy(() -> claimHandler.handle(new ClaimCaseCommand(caseId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void offDutyClaimDenied() {
		UUID caseId = insertQueuedCase("RC-CLAIM-OFF");
		authenticate("investigator.demo");

		assertThatThrownBy(() -> claimHandler.handle(new ClaimCaseCommand(caseId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void commanderCanClaimWithoutOnDutyShift() {
		UUID caseId = insertQueuedCase("RC-CLAIM-CMD");
		authenticate("commander.ward.demo");

		var detail = claimHandler.handle(new ClaimCaseCommand(caseId));

		assertThat(detail.status()).isEqualTo(InternalCaseStatus.VERIFYING.name());
		assertThat(loadOfficerId(caseId)).isEqualTo(COMMANDER_WARD);
		assertThat(primaryAssignmentExists(caseId, COMMANDER_WARD)).isTrue();
	}

	@Test
	void wrongUnitClaimDenied() {
		UUID caseId = insertQueuedCase("RC-CLAIM-UNIT");
		authenticate("officer.ward524");

		assertThatThrownBy(() -> claimHandler.handle(new ClaimCaseCommand(caseId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void wrongPhaseClaimDenied() {
		UUID caseId = insertQueuedCase("RC-CLAIM-PHASE");
		jdbc.update(
				"UPDATE report_cases SET status = ? WHERE id = ?",
				InternalCaseStatus.VERIFYING.name(),
				caseId);
		authenticate("officer.demo");

		assertThatThrownBy(() -> claimHandler.handle(new ClaimCaseCommand(caseId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void sameOfficerCanClaimMultipleNewCases() {
		UUID caseId1 = insertQueuedCase("RC-CLAIM-M1");
		UUID caseId2 = insertQueuedCase("RC-CLAIM-M2");
		authenticate("officer.demo");

		claimHandler.handle(new ClaimCaseCommand(caseId1));
		claimHandler.handle(new ClaimCaseCommand(caseId2));

		assertThat(loadOfficerId(caseId1)).isEqualTo(OFFICER_DEMO);
		assertThat(loadOfficerId(caseId2)).isEqualTo(OFFICER_DEMO);
		assertThat(primaryAssignmentExists(caseId1, OFFICER_DEMO)).isTrue();
		assertThat(primaryAssignmentExists(caseId2, OFFICER_DEMO)).isTrue();
	}

	private UUID insertInvestigationQueueCase(String caseCode) {
		UUID caseId = UUID.randomUUID();
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    handling_unit_id, receiving_unit_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				UUID.fromString("e0000001-0000-4000-8000-000000000004"),
				"Investigation claim test case",
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt),
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name(),
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				"12",
				"7948",
				"Test address",
				UNIT_PA05,
				UNIT_W7948,
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
		return caseId;
	}

	private UUID insertQueuedCase(String caseCode) {
		return QueuedCaseTestFixtures.insertQueuedCase(
				jdbc, caseCode, UNIT_W7948, UNIT_W7948, "7948", null, "Claim test case");
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private UUID loadOfficerId(UUID caseId) {
		return jdbc.queryForObject(
				"""
				SELECT user_id
				FROM case_assignments
				WHERE case_id = ? AND assignment_role = 'PRIMARY' AND removed_at IS NULL
				""",
				UUID.class,
				caseId);
	}

	private String loadCaseStatus(UUID caseId) {
		return jdbc.queryForObject("SELECT status FROM report_cases WHERE id = ?", String.class, caseId);
	}

	private boolean primaryAssignmentExists(UUID caseId, UUID userId) {
		Long count = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_assignments
				WHERE case_id = ? AND user_id = ? AND assignment_role = 'PRIMARY' AND removed_at IS NULL
				""",
				Long.class,
				caseId,
				userId);
		return count != null && count > 0;
	}

	private Long eventCount(UUID caseId, String eventType) {
		return jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = ?",
				Long.class,
				caseId,
				eventType);
	}
}
