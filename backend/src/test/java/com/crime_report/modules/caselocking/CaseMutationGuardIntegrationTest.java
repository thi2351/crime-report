package com.crime_report.modules.caselocking;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.caselocking.business.command.AcquireCaseLockCommand;
import com.crime_report.modules.caselocking.business.command.AcquireCaseLockHandler;
import com.crime_report.modules.caselocking.service.AssignIntentService;
import com.crime_report.modules.reportCase.business.command.AssignCaseCommand;
import com.crime_report.modules.reportCase.business.command.AssignCaseHandler;
import com.crime_report.modules.reportCase.business.command.ChangeCaseStatusCommand;
import com.crime_report.modules.reportCase.business.command.ChangeCaseStatusHandler;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.QueuedCaseTestFixtures;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class CaseMutationGuardIntegrationTest {

	private static final UUID OFFICER_A = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID OFFICER_B = UUID.fromString("b0000001-0000-4000-8000-000000000012");
	private static final UUID INVESTIGATOR = UUID.fromString("b0000001-0000-4000-8000-000000000003");
	private static final UUID COMMANDER_WARD = UUID.fromString("b0000001-0000-4000-8000-000000000004");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");

	@Autowired
	private AcquireCaseLockHandler acquireLockHandler;

	@Autowired
	private ChangeCaseStatusHandler changeStatusHandler;

	@Autowired
	private AssignCaseHandler assignCaseHandler;

	@Autowired
	private AssignIntentService assignIntentService;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void cleanData() {
		jdbc.update("""
				DELETE FROM case_assignments WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-MUT-%'
				)
				""");
		jdbc.update("""
				DELETE FROM case_events WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-MUT-%'
				)
				""");
		jdbc.update("DELETE FROM report_cases WHERE case_code LIKE 'RC-MUT-%'");
	}

	@Test
	void statusChangeBlockedWhenAnotherOfficerHoldsLock() {
		UUID caseId = seedVerifyingCase("RC-MUT-LOCK");
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, OFFICER_A);

		authenticate("investigator.demo3");
		acquireLockHandler.handle(new AcquireCaseLockCommand(caseId, OFFICER_B));

		authenticate("officer.demo");
		assertThatThrownBy(() -> changeStatusHandler.handle(new ChangeCaseStatusCommand(
				caseId,
				InternalCaseStatus.WAITING_FOR_TRANSFER,
				"test",
				1,
				null,
				null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.LOCKED));
	}

	@Test
	void concurrentAssignIntentAllowsOnlyOneCommander() throws Exception {
		UUID caseId = seedVerifyingCase("RC-MUT-ASSIGN");
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, OFFICER_A);

		var executor = Executors.newFixedThreadPool(2);
		var start = new CountDownLatch(1);
		var done = new CountDownLatch(2);
		var successes = new AtomicInteger();
		var conflicts = new AtomicInteger();

		executor.submit(() -> runAssign(caseId, start, done, successes, conflicts, "commander.ward.demo"));
		executor.submit(() -> runAssign(caseId, start, done, successes, conflicts, "commander.province.demo"));
		start.countDown();
		done.await();
		executor.shutdown();

		assertThat(successes.get()).isEqualTo(1);
		assertThat(conflicts.get()).isEqualTo(1);
	}

	@Test
	void assignBlockedWhileSameCommanderAlreadyHoldsTheIntentLock() {
		UUID caseId = seedVerifyingCase("RC-MUT-ASSIGN-SELF");
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, OFFICER_A);
		authenticate("commander.ward.demo");

		assertThat(assignIntentService.tryAcquire(caseId, COMMANDER_WARD)).isTrue();
		try {
			assertThatThrownBy(() -> assignCaseHandler.handle(new AssignCaseCommand(caseId, INVESTIGATOR, 1)))
					.isInstanceOf(ValidatorException.class)
					.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.CONFLICT));
		} finally {
			assignIntentService.release(caseId, COMMANDER_WARD);
		}
	}

	private void runAssign(
			UUID caseId,
			CountDownLatch start,
			CountDownLatch done,
			AtomicInteger successes,
			AtomicInteger conflicts,
			String commanderUsername) {
		try {
			start.await();
			authenticate(commanderUsername);
			assignCaseHandler.handle(new AssignCaseCommand(caseId, INVESTIGATOR, 1));
			successes.incrementAndGet();
		} catch (ValidatorException ex) {
			if (ex.getHttpCode() == HttpStatus.CONFLICT) {
				conflicts.incrementAndGet();
			} else {
				throw ex;
			}
		} catch (Exception ex) {
			throw new RuntimeException(ex);
		} finally {
			done.countDown();
		}
	}

	private UUID seedVerifyingCase(String caseCode) {
		UUID caseId = QueuedCaseTestFixtures.insertQueuedCase(
				jdbc, caseCode, UNIT_W7948, UNIT_W7948, "7948", null, "Mutation guard test");
		jdbc.update("UPDATE report_cases SET status = ? WHERE id = ?", InternalCaseStatus.VERIFYING.name(), caseId);
		return caseId;
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}
}
