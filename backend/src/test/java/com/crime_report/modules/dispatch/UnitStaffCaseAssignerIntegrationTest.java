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
	private static final UUID SAIGON_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000004");
	private static final UUID PROVINCE_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000002");
	private static final UUID INVESTIGATOR_BANCO_SOCIAL = UUID.fromString("b0000001-0000-4000-8000-00000000001a");
	private static final UUID UNIT_BANCO = UUID.fromString("f0000001-0000-4000-8000-000000000003");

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
	void autoStaffAssignsOnDutyInvestigatorInReceivingUnit() {
		UUID caseId = UUID.randomUUID();
		insertTransferredCase(caseId, "RC-STAFF-001", WARD_UNIT_ID, CATEGORY_DRUGS);

		unitStaffCaseAssigner.assign(caseId);

		UUID officerId = jdbc.queryForObject(
				"SELECT primary_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId);
		String reason = jdbc.queryForObject(
				"SELECT reason FROM case_dispatch_audits WHERE case_id = ? ORDER BY created_at DESC LIMIT 1",
				String.class,
				caseId);
		Long onDutyAtUnit = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM duty_shifts
				WHERE user_id = ? AND unit_id = ? AND role_on_duty = 'INVESTIGATOR'
				  AND starts_at <= CURRENT_TIMESTAMP AND CURRENT_TIMESTAMP < ends_at
				""",
				Long.class,
				officerId,
				WARD_UNIT_ID);

		assertThat(officerId).isNotNull();
		assertThat(onDutyAtUnit).isEqualTo(1L);
		assertThat(reason).isEqualTo(DispatchAuditReason.UNIT_AUTO_STAFFED.name());
	}

	@Test
	void noOnDutyInvestigatorLeavesOfficerNullAndAuditsFailure() {
		jdbc.update(
				"UPDATE duty_shifts SET ends_at = ? WHERE unit_id = ?",
				Timestamp.from(Instant.parse("2020-01-01T00:00:00Z")),
				SAIGON_UNIT_ID);

		UUID caseId = UUID.randomUUID();
		insertTransferredCase(caseId, "RC-STAFF-NO-DUTY", SAIGON_UNIT_ID, CATEGORY_SOCIAL_ORDER);

		unitStaffCaseAssigner.assign(caseId);

		UUID officerId = jdbc.queryForObject(
				"SELECT primary_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId);
		String reason = jdbc.queryForObject(
				"SELECT reason FROM case_dispatch_audits WHERE case_id = ? ORDER BY created_at DESC LIMIT 1",
				String.class,
				caseId);

		assertThat(officerId).isNull();
		assertThat(reason).isEqualTo(DispatchAuditReason.NO_ON_DUTY_INVESTIGATOR.name());
	}

	@Test
	void provincialTransferAutoStaffsOnDutyInvestigator() {
		UUID caseId = UUID.randomUUID();
		insertTransferredCase(caseId, "RC-STAFF-P12", PROVINCE_UNIT_ID, CATEGORY_SOCIAL_ORDER);

		unitStaffCaseAssigner.assign(caseId);

		UUID officerId = jdbc.queryForObject(
				"SELECT primary_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId);
		String reason = jdbc.queryForObject(
				"SELECT reason FROM case_dispatch_audits WHERE case_id = ? ORDER BY created_at DESC LIMIT 1",
				String.class,
				caseId);
		Long onDutyAtUnit = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM duty_shifts
				WHERE user_id = ? AND unit_id = ? AND role_on_duty = 'INVESTIGATOR'
				  AND starts_at <= CURRENT_TIMESTAMP AND CURRENT_TIMESTAMP < ends_at
				""",
				Long.class,
				officerId,
				PROVINCE_UNIT_ID);

		assertThat(officerId).isNotNull();
		assertThat(onDutyAtUnit).isEqualTo(1L);
		assertThat(reason).isEqualTo(DispatchAuditReason.UNIT_AUTO_STAFFED.name());
	}

	@Test
	void loadBalancePicksInvestigatorWithLowerOpenLoadAtUnit() {
		UUID secondSocialInvestigatorId = UUID.fromString("b0000001-0000-4000-8000-00000000001f");
		UUID secondSocialShiftId = UUID.fromString("e0000001-0000-4000-8000-000000000015");
		jdbc.update(
				"""
				INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at)
				VALUES (?, 'investigator.banco.social2', 'inv.banco.social2@demo.local',
				        '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
				""",
				secondSocialInvestigatorId);
		jdbc.update(
				"INSERT INTO user_roles (user_id, role_id) VALUES (?, 'a0000001-0000-4000-8000-000000000003')",
				secondSocialInvestigatorId);
		jdbc.update(
				"""
				INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at)
				VALUES (?, ?, 'WARD', '12', '2572', ?, CURRENT_TIMESTAMP)
				""",
				UUID.fromString("c0000001-0000-4000-8000-00000000001f"),
				secondSocialInvestigatorId,
				UNIT_BANCO);
		jdbc.update(
				"""
				INSERT INTO duty_shifts (
				    id, user_id, unit_id, role_on_duty, province_code, ward_code,
				    starts_at, ends_at, created_at
				) VALUES (?, ?, ?, 'INVESTIGATOR', '12', '2572', ?, ?, CURRENT_TIMESTAMP)
				""",
				secondSocialShiftId,
				secondSocialInvestigatorId,
				UNIT_BANCO,
				Timestamp.from(Instant.parse("2026-01-01T00:00:00Z")),
				Timestamp.from(Instant.parse("2027-01-01T00:00:00Z")));

		jdbc.update(
				"""
				UPDATE duty_shifts SET ends_at = ?
				WHERE unit_id = ? AND role_on_duty = 'INVESTIGATOR'
				  AND user_id NOT IN (?, ?)
				""",
				Timestamp.from(Instant.parse("2020-01-01T00:00:00Z")),
				UNIT_BANCO,
				INVESTIGATOR_BANCO_SOCIAL,
				secondSocialInvestigatorId);

		Instant now = Instant.now();
		for (int i = 0; i < 5; i++) {
			insertTransferredCaseAssigned(
					UUID.randomUUID(),
					"RC-STAFF-LOAD-" + i,
					UNIT_BANCO,
					CATEGORY_SOCIAL_ORDER,
					INVESTIGATOR_BANCO_SOCIAL,
					now);
		}

		UUID caseId = UUID.randomUUID();
		insertTransferredCase(caseId, "RC-STAFF-BALANCE", UNIT_BANCO, CATEGORY_SOCIAL_ORDER);

		unitStaffCaseAssigner.assign(caseId);

		UUID officerId = jdbc.queryForObject(
				"SELECT primary_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId);

		assertThat(officerId).isEqualTo(secondSocialInvestigatorId);
		assertThat(officerId).isNotEqualTo(INVESTIGATOR_BANCO_SOCIAL);
	}

	@Test
	void redispatchIsIdempotentAfterAutoStaff() {
		UUID caseId = UUID.randomUUID();
		insertTransferredCase(caseId, "RC-STAFF-IDEM", WARD_UNIT_ID, CATEGORY_SOCIAL_ORDER);

		unitStaffCaseAssigner.assign(caseId);
		UUID firstOfficer = jdbc.queryForObject(
				"SELECT primary_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId);

		unitStaffCaseAssigner.assign(caseId);

		assertThat(jdbc.queryForObject(
				"SELECT primary_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId))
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

		UUID assignedOfficerId = jdbc.queryForObject(
				"SELECT primary_officer_id FROM report_cases WHERE id = ?", UUID.class, caseId);
		String username = jdbc.queryForObject(
				"SELECT username FROM users WHERE id = ?", String.class, assignedOfficerId);

		authenticate(username);
		var query = filterValidator.validateAndBuild(
				0, 20, "desc", null, null, null, null, null, null, null, true, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-STAFF-QUEUE");
		assertThat(page.content().get(0).primaryOfficerId()).isEqualTo(assignedOfficerId);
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
				    handling_unit_id, primary_officer_id, receiving_unit_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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
				unitId,
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
	}
}
