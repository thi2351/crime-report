package com.crime_report.modules.dispatch;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.dispatch.service.UnitStaffCaseAssigner;
import com.crime_report.modules.reportCase.business.query.GetInternalReportCasesQueryHandler;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.InternalReportCaseListFilterValidator;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:unit_staff_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class UnitStaffCaseAssignerIntegrationTest {

	private static final UUID CATEGORY_SOCIAL_ORDER = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID CATEGORY_DRUGS = UUID.fromString("e0000001-0000-4000-8000-000000000002");
	private static final UUID WARD_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID PROVINCE_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000002");
	private static final UUID INVESTIGATOR_DEMO2 = UUID.fromString("b0000001-0000-4000-8000-000000000009");
	private static final UUID INVESTIGATOR_DEMO3 = UUID.fromString("b0000001-0000-4000-8000-000000000012");
	private static final UUID SHIFT_INVESTIGATOR_DEMO2 = UUID.fromString("e0000001-0000-4000-8000-000000000005");

	@Autowired
	private UnitStaffCaseAssigner unitStaffCaseAssigner;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private InternalReportCaseListFilterValidator filterValidator;

	@Autowired
	private GetInternalReportCasesQueryHandler listHandler;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void autoStaffAssignsDeskMatchedInvestigatorInReceivingUnit() {
		UUID caseId = UUID.randomUUID();
		insertTransferredCase(caseId, "RC-STAFF-001", WARD_UNIT_ID, CATEGORY_DRUGS);

		unitStaffCaseAssigner.assign(caseId);

		UUID officerId = jdbc.queryForObject(
				"SELECT assigned_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId);
		String reason = jdbc.queryForObject(
				"SELECT reason FROM case_dispatch_audits WHERE case_id = ? ORDER BY created_at DESC LIMIT 1",
				String.class,
				caseId);

		assertThat(officerId).isEqualTo(INVESTIGATOR_DEMO3);
		assertThat(reason).isEqualTo(DispatchAuditReason.UNIT_AUTO_STAFFED.name());
	}

	@Test
	void noOnDutyInvestigatorLeavesOfficerNullAndAuditsFailure() {
		UUID caseId = UUID.randomUUID();
		insertTransferredCase(caseId, "RC-STAFF-NO-DUTY", PROVINCE_UNIT_ID, CATEGORY_SOCIAL_ORDER);

		unitStaffCaseAssigner.assign(caseId);

		UUID officerId = jdbc.queryForObject(
				"SELECT assigned_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId);
		String reason = jdbc.queryForObject(
				"SELECT reason FROM case_dispatch_audits WHERE case_id = ? ORDER BY created_at DESC LIMIT 1",
				String.class,
				caseId);

		assertThat(officerId).isNull();
		assertThat(reason).isEqualTo(DispatchAuditReason.NO_ON_DUTY_INVESTIGATOR.name());
	}

	@Test
	void loadBalancePicksInvestigatorWithLowerOpenLoadWhenDeskPoolFallsBack() {
		jdbc.update(
				"UPDATE duty_shifts SET ends_at = ? WHERE id = ?",
				Timestamp.from(Instant.parse("2020-01-01T00:00:00Z")),
				SHIFT_INVESTIGATOR_DEMO2);

		Instant now = Instant.now();
		for (int i = 0; i < 5; i++) {
			insertTransferredCaseAssigned(
					UUID.randomUUID(),
					"RC-STAFF-LOAD-" + i,
					WARD_UNIT_ID,
					CATEGORY_SOCIAL_ORDER,
					INVESTIGATOR_DEMO3,
					now);
		}

		UUID caseId = UUID.randomUUID();
		insertTransferredCase(caseId, "RC-STAFF-BALANCE", WARD_UNIT_ID, CATEGORY_SOCIAL_ORDER);

		unitStaffCaseAssigner.assign(caseId);

		UUID officerId = jdbc.queryForObject(
				"SELECT assigned_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId);

		assertThat(officerId).isNotEqualTo(INVESTIGATOR_DEMO3);
		assertThat(officerId).isNotNull();
	}

	@Test
	void redispatchIsIdempotentAfterAutoStaff() {
		UUID caseId = UUID.randomUUID();
		insertTransferredCase(caseId, "RC-STAFF-IDEM", WARD_UNIT_ID, CATEGORY_SOCIAL_ORDER);

		unitStaffCaseAssigner.assign(caseId);
		UUID firstOfficer = jdbc.queryForObject(
				"SELECT assigned_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId);

		unitStaffCaseAssigner.assign(caseId);

		assertThat(jdbc.queryForObject(
				"SELECT assigned_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId))
				.isEqualTo(firstOfficer);
		assertThat(jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_dispatch_audits
				WHERE case_id = ? AND reason = ?
				""",
				Long.class,
				caseId,
				DispatchAuditReason.UNIT_AUTO_STAFFED.name())).isEqualTo(1L);
	}

	@Test
	void assignedInvestigatorSeesCaseInAssignedToMeQueue() {
		UUID caseId = UUID.randomUUID();
		insertTransferredCase(caseId, "RC-STAFF-QUEUE", WARD_UNIT_ID, CATEGORY_DRUGS);

		unitStaffCaseAssigner.assign(caseId);

		authenticate("investigator.demo3");
		var query = filterValidator.validateAndBuild(
				0, 20, "desc", null, null, null, null, null, null, null, true, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-STAFF-QUEUE");
		assertThat(page.content().get(0).assignedOfficerId()).isEqualTo(INVESTIGATOR_DEMO3);
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private void insertTransferredCase(UUID caseId, String caseCode, UUID unitId, UUID categoryId) {
		insertTransferredCaseAssigned(caseId, caseCode, unitId, categoryId, null, Instant.parse("2026-04-01T10:00:00Z"));
	}

	private void insertTransferredCaseAssigned(
			UUID caseId,
			String caseCode,
			UUID unitId,
			UUID categoryId,
			UUID assignedOfficerId,
			Instant reportedAt) {
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    assigned_unit_id, assigned_officer_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				categoryId,
				"Unit staff integration test case",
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
				unitId,
				assignedOfficerId,
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
	}
}
