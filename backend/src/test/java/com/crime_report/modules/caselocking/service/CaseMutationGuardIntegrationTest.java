package com.crime_report.modules.caselocking.service;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.caselocking.business.command.AcquireCaseLockCommand;
import com.crime_report.modules.caselocking.business.command.AcquireCaseLockHandler;
import com.crime_report.modules.caselocking.service.AssignIntentService;
import com.crime_report.modules.reportCase.lifecycle.AssignCaseCommand;
import com.crime_report.modules.reportCase.lifecycle.AssignCaseHandler;
import com.crime_report.modules.reportCase.lifecycle.ChangeCaseStatusCommand;
import com.crime_report.modules.reportCase.lifecycle.ChangeCaseStatusHandler;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.QueuedCaseTestFixtures;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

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

class CaseMutationGuardIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID OFFICER_A = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID INVESTIGATOR = UUID.fromString("b0000001-0000-4000-8000-000000000003");
	private static final UUID COMMANDER_WARD = UUID.fromString("b0000001-0000-4000-8000-000000000021");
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
		com.crime_report.testsupport.TestCaseCleanup.deleteCasesWhere(jdbc, "case_code LIKE 'RC-MUT-%'");
	}

	@Test
	void statusChangeBlockedWhenAnotherOfficerHoldsLock() {
		UUID caseId = seedVerifyingCase("RC-MUT-LOCK");
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, OFFICER_A);

		authenticate("investigator.demo3");
		acquireLockHandler.handle(new AcquireCaseLockCommand(caseId));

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

		ExecutorService executor = Executors.newFixedThreadPool(2);
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		AtomicInteger successes = new AtomicInteger();
		AtomicInteger conflicts = new AtomicInteger();
		List<Throwable> errors = new CopyOnWriteArrayList<>();

		for (String commanderUsername : List.of("commander.ward.demo", "commander.province.demo")) {
			executor.submit(() -> runAssign(
					caseId, ready, start, successes, conflicts, errors, commanderUsername));
		}

		assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
		start.countDown();
		executor.shutdown();
		assertThat(executor.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

		assertThat(errors).isEmpty();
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
			CountDownLatch ready,
			CountDownLatch start,
			AtomicInteger successes,
			AtomicInteger conflicts,
			List<Throwable> errors,
			String commanderUsername) {
		boolean readySignaled = false;
		try {
			authenticate(commanderUsername);
			ready.countDown();
			readySignaled = true;
			start.await();
			assignCaseHandler.handle(new AssignCaseCommand(caseId, INVESTIGATOR, 1));
			successes.incrementAndGet();
		} catch (ValidatorException ex) {
			if (ex.getHttpCode() == HttpStatus.CONFLICT) {
				conflicts.incrementAndGet();
			} else {
				errors.add(ex);
			}
		} catch (Exception ex) {
			errors.add(ex);
		} finally {
			if (!readySignaled) {
				ready.countDown();
			}
			TestSecurityContext.clear();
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
