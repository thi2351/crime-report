package com.crime_report.modules.dispatch;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.dispatch.service.DispatchCaseAssigner;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:report_case_test_dispatch;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class AutoDispatchIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID OFFICER_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID OFFICER_DEMO2 = UUID.fromString("b0000001-0000-4000-8000-000000000008");
	private static final UUID PROVINCIAL_DUTY_OFFICER = UUID.fromString("b0000001-0000-4000-8000-000000000020");
	private static final UUID UNIT_P12 = UUID.fromString("f0000001-0000-4000-8000-000000000002");
	private static final UUID INVESTIGATOR_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000003");
	private static final UUID SHIFT_OFFICER_DEMO = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");

	@MockitoBean
	EvidenceStorageService storageService;

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private DispatchCaseAssigner dispatchCaseAssigner;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void resetDispatchIntegrationCases() {
		jdbc.update("DELETE FROM case_dispatch_audits");
		jdbc.update("""
				DELETE FROM citizen_case_links WHERE case_id IN (
				    SELECT id FROM report_cases
				    WHERE description IN ('Auto-dispatch integration test case', 'seed case')
				)
				""");
		jdbc.update("""
				DELETE FROM report_cases
				WHERE description IN ('Auto-dispatch integration test case', 'seed case')
				""");
	}

	@Test
	void dispatchAssignsWard7948CaseToOnDutyDutyOfficer() {
		UUID caseId = submitCase("dispatch.happy", "SOCIAL_ORDER", "12", "7948");

		dispatchCaseAssigner.assign(caseId);

		var assignment = loadAssignment(caseId);
		assertThat(assignment.officerId()).isIn(OFFICER_DEMO, OFFICER_DEMO2);
		assertThat(assignment.unitId()).isEqualTo(UNIT_W7948);
		assertThat(assignment.autoAssigned()).isTrue();
		assertThat(assignment.status()).isEqualTo("NEW");

		String reason = jdbc.queryForObject(
				"SELECT reason FROM case_dispatch_audits WHERE case_id = ?",
				String.class,
				caseId);
		assertThat(reason).isEqualTo(DispatchAuditReason.LOAD_BALANCED.name());

		Long assignmentEvents = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = 'OFFICER_ASSIGNED'",
				Long.class,
				caseId);
		assertThat(assignmentEvents).isEqualTo(1L);
	}

	@Test
	void threeCasesIn7948SpreadAcrossBothDutyOfficers() {
		Set<UUID> officers = new HashSet<>();
		for (int i = 0; i < 3; i++) {
			UUID caseId = submitCase("dispatch.spread." + i, "SOCIAL_ORDER", "12", "7948");
			dispatchCaseAssigner.assign(caseId);
			officers.add(loadAssignment(caseId).officerId());
		}
		assertThat(officers).hasSizeGreaterThanOrEqualTo(2);
	}

	@Test
	void wardWithoutOnDutyShiftRemainsUnassigned() {
		jdbc.update(
				"""
				UPDATE duty_shifts SET ends_at = ?
				WHERE province_code = '12' AND ward_code = '524'
				""",
				Timestamp.from(Instant.parse("2020-01-01T00:00:00Z")));

		UUID caseId = submitCase("dispatch.noward", "SOCIAL_ORDER", "12", "524");

		dispatchCaseAssigner.assign(caseId);

		var assignment = loadAssignment(caseId);
		assertThat(assignment.officerId()).isNull();
		assertThat(assignment.autoAssigned()).isFalse();

		String reason = jdbc.queryForObject(
				"SELECT reason FROM case_dispatch_audits WHERE case_id = ?",
				String.class,
				caseId);
		assertThat(reason).isEqualTo(DispatchAuditReason.NO_WARD_ON_DUTY.name());
	}

	@Test
	void redispatchIsIdempotent() {
		UUID caseId = submitCase("dispatch.idempotent", "SOCIAL_ORDER", "12", "7948");
		dispatchCaseAssigner.assign(caseId);
		UUID firstOfficer = loadAssignment(caseId).officerId();

		dispatchCaseAssigner.assign(caseId);

		assertThat(loadAssignment(caseId).officerId()).isEqualTo(firstOfficer);
		assertThat(jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_dispatch_audits WHERE case_id = ?",
				Long.class,
				caseId)).isEqualTo(1L);
	}

	@Test
	void expiredShiftExcluded_activeOfficerStillReceivesCase() {
		jdbc.update(
				"UPDATE duty_shifts SET ends_at = ? WHERE id = ?",
				Timestamp.from(Instant.parse("2020-01-01T00:00:00Z")),
				SHIFT_OFFICER_DEMO);

		UUID caseId = submitCase("dispatch.expired", "SOCIAL_ORDER", "12", "7948");
		dispatchCaseAssigner.assign(caseId);

		assertThat(loadAssignment(caseId).officerId()).isEqualTo(OFFICER_DEMO2);
	}

	@Test
	void openLoadCountsOnlyWithinSameWard() {
		Instant now = Instant.now();
		for (int i = 0; i < 5; i++) {
			insertAssignedCase(
					UUID.randomUUID(),
					"RC-OTHER-WARD-" + i,
					"12",
					"524",
					OFFICER_DEMO,
					now);
		}
		insertAssignedCase(
				UUID.randomUUID(),
				"RC-7948-DEMO2",
				"12",
				"7948",
				OFFICER_DEMO2,
				now);

		UUID caseId = submitCase("dispatch.wardscope", "SOCIAL_ORDER", "12", "7948");
		dispatchCaseAssigner.assign(caseId);

		assertThat(loadAssignment(caseId).officerId()).isEqualTo(OFFICER_DEMO);
	}

	@Test
	void provinceEscalationReassignsToProvinceOnDutyOfficer() {
		UUID caseId = submitCase("dispatch.province.esc", "SOCIAL_ORDER", "12", "7948");
		dispatchCaseAssigner.assign(caseId);
		assertThat(loadAssignment(caseId).officerId()).isIn(OFFICER_DEMO, OFFICER_DEMO2);

		dispatchCaseAssigner.assignForProvinceEscalation(caseId);

		var assignment = loadAssignment(caseId);
		assertThat(assignment.officerId()).isEqualTo(PROVINCIAL_DUTY_OFFICER);
		assertThat(assignment.unitId()).isEqualTo(UNIT_P12);

		String reason = jdbc.queryForObject(
				"SELECT reason FROM case_dispatch_audits WHERE case_id = ? ORDER BY created_at DESC LIMIT 1",
				String.class,
				caseId);
		assertThat(reason).isEqualTo(DispatchAuditReason.PROVINCE_ESCALATION_LOAD_BALANCED.name());
	}

	@Test
	void cyberCategoryStillAssignsDutyOfficerNeverInvestigator() {
		UUID caseId = submitCase("dispatch.cyber", "CYBER", "12", "7948");

		dispatchCaseAssigner.assign(caseId);

		UUID assignedOfficer = loadAssignment(caseId).officerId();
		assertThat(assignedOfficer).isIn(OFFICER_DEMO, OFFICER_DEMO2);
		assertThat(assignedOfficer).isNotEqualTo(INVESTIGATOR_DEMO);
	}

	private UUID submitCase(String username, String categoryCode, String provinceCode, String wardCode) {
		UUID userId = registerAndAuthenticate(username, username + "@test.local");
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				categoryCode,
				"Auto-dispatch integration test case",
				null,
				10.7720,
				106.6979,
				provinceCode,
				wardCode,
				"Test address",
				new SubmitReportCaseCommand.UrgencyAnswers(false, false, false),
				List.of(),
				subjectLookupKey));
		return result.caseId();
	}

	private UUID registerAndAuthenticate(String username, String email) {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(username, email));
		var jwt = jwtDecoder.decode(registered.accessToken());
		TestSecurityContext.setJwt(jwt, jwtAuthenticationConverter);
		return jwtTokenService.fromJwt(jwt).id();
	}

	private AssignmentRow loadAssignment(UUID caseId) {
		return jdbc.queryForObject(
				"""
				SELECT primary_officer_id, handling_unit_id, auto_assigned, status
				FROM report_cases WHERE id = ?
				""",
				(rs, rowNum) -> new AssignmentRow(
						rs.getObject("primary_officer_id", UUID.class),
						rs.getObject("handling_unit_id", UUID.class),
						rs.getBoolean("auto_assigned"),
						rs.getString("status")),
				caseId);
	}

	private record AssignmentRow(UUID officerId, UUID unitId, boolean autoAssigned, String status) {
	}

	private void insertAssignedCase(
			UUID caseId,
			String caseCode,
			String provinceCode,
			String wardCode,
			UUID officerId,
			Instant reportedAt) {
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    province_code, ward_code, primary_officer_id, handling_unit_id, receiving_unit_id,
				    version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				"seed case",
				Timestamp.from(reportedAt),
				"NEW",
				false,
				false,
				false,
				provinceCode,
				wardCode,
				officerId,
				UNIT_W7948,
				UNIT_W7948,
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
	}
}
