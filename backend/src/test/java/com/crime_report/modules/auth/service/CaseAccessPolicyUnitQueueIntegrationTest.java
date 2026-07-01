package com.crime_report.modules.auth.service;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.business.command.ChangeCaseStatusCommand;
import com.crime_report.modules.reportCase.business.command.ChangeCaseStatusHandler;
import com.crime_report.modules.reportCase.business.command.CloseCaseCommand;
import com.crime_report.modules.reportCase.business.command.CloseCaseHandler;
import com.crime_report.modules.reportCase.business.query.GetInternalReportCaseDetailQueryHandler;
import com.crime_report.modules.reportCase.docEntities.repository.CaseAssignmentJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.QueuedCaseTestFixtures;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class CaseAccessPolicyUnitQueueIntegrationTest {

	private static final UUID OFFICER_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID INVESTIGATOR_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000003");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W2572 = UUID.fromString("f0000001-0000-4000-8000-000000000003");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private ChangeCaseStatusHandler changeCaseStatusHandler;

	@Autowired
	private CloseCaseHandler closeCaseHandler;

	@Autowired
	private GetInternalReportCaseDetailQueryHandler detailQueryHandler;

	@Autowired
	private CaseAssignmentJdbcRepository caseAssignmentRepository;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void cleanAccessTestData() {
		jdbc.update("""
				DELETE FROM case_assignments WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-ACCESS-%'
				)
				""");
		jdbc.update("""
				DELETE FROM case_events WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-ACCESS-%'
				)
				""");
		jdbc.update("DELETE FROM report_cases WHERE case_code LIKE 'RC-ACCESS-%'");
	}

	@Test
	void t05_unitPeerCanViewButNotMutateUnclaimedCase() {
		UUID caseId = QueuedCaseTestFixtures.insertQueuedCase(
				jdbc, "RC-ACCESS-T05", UNIT_W7948, UNIT_W7948, "7948");

		authenticate("officer.demo2");
		assertThatCode(() -> detailQueryHandler.handle(caseId)).doesNotThrowAnyException();

		assertThatThrownBy(() -> changeCaseStatusHandler.handle(
				new ChangeCaseStatusCommand(caseId, InternalCaseStatus.SPAM, null, 1, null, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void t05b_supportingStaffCanMutate() {
		UUID caseId = insertInvestigationCase("RC-ACCESS-T05B", OFFICER_DEMO, UNIT_W7948);
		caseAssignmentRepository.insertPrimary(
				caseId, OFFICER_DEMO, OFFICER_DEMO, Instant.parse("2026-06-27T09:00:00Z"));
		caseAssignmentRepository.insertSupporting(
				caseId, INVESTIGATOR_DEMO, OFFICER_DEMO, Instant.parse("2026-06-27T10:00:00Z"));

		authenticate("investigator.demo");
		assertThatCode(() -> closeCaseHandler.handle(
				new CloseCaseCommand(caseId, InternalCaseStatus.RESOLVED, 1, "Investigation complete", null, null)))
				.doesNotThrowAnyException();
	}

	@Test
	void t05c_receivingUnitReadOnlyAfterTransfer() {
		UUID caseId = QueuedCaseTestFixtures.insertQueuedCase(
				jdbc, "RC-ACCESS-T05C", UNIT_W2572, UNIT_W7948, "7948");

		authenticate("officer.demo");
		assertThatCode(() -> detailQueryHandler.handle(caseId)).doesNotThrowAnyException();

		assertThatThrownBy(() -> changeCaseStatusHandler.handle(
				new ChangeCaseStatusCommand(caseId, InternalCaseStatus.SPAM, null, 1, null, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	private UUID insertInvestigationCase(String caseCode, UUID primaryOfficerId, UUID handlingUnitId) {
		return QueuedCaseTestFixtures.insertCase(
				jdbc,
				caseCode,
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				handlingUnitId,
				handlingUnitId,
				"7948",
				primaryOfficerId,
				"access policy test");
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}
}
