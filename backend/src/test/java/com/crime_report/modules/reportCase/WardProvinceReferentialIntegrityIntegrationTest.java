package com.crime_report.modules.reportCase;

import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalReportCaseListFilter;
import com.crime_report.modules.reportCase.domain.InternalReportCaseSortKey;
import com.crime_report.shared.pagination.SortDirection;
import com.crime_report.testsupport.AbstractPostgresIntegrationTest;
import com.crime_report.testsupport.DispatchRoutingTestFixtures;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Regression coverage for the V28/V29 saga: province_code/ward_code must stay String end-to-end
 * (matching Java/JWT/frontend) while still being FK-enforced against provinces/wards via the
 * generated {@code code}/{@code province_code} shadow columns (V29). Runs against a real Postgres
 * container with real Flyway migrations — see {@link AbstractPostgresIntegrationTest} for why H2
 * can't catch this class of bug.
 */
class WardProvinceReferentialIntegrityIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final String SUBMIT_CASE_DESCRIPTION = "Ward/province FK regression test case";

	@MockitoBean
	EvidenceStorageService storageService;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private PoliceUnitJdbcRepository policeUnitRepository;

	@Autowired
	private ReportCaseJdbcRepository reportCaseRepository;

	@Autowired
	private DispatchQueryRepository dispatchQueryRepository;

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private SubmitReportCaseHandler submitHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JwtTokenService jwtTokenService;

	// --- FK enforcement (V29's generated shadow-column FK) ---

	@Test
	void policeUnitInsertSucceedsWithValidProvinceAndWard() {
		jdbc.update(
				"""
				INSERT INTO police_units (
				    id, code, name, unit_type, unit_level, province_code, ward_code,
				    location, is_active, created_at, updated_at
				) VALUES (
				    gen_random_uuid(), 'FK-TEST-VALID', 'FK test valid', 'GENERAL_POLICE', 'WARD', '12', '7948',
				    ST_SetSRID(ST_MakePoint(106.6979, 10.7720), 4326)::geography, FALSE, now(), now()
				)
				""");

		Long count = jdbc.queryForObject(
				"SELECT COUNT(*) FROM police_units WHERE code = 'FK-TEST-VALID'", Long.class);
		assertThat(count).isEqualTo(1L);

		jdbc.update("DELETE FROM police_units WHERE code = 'FK-TEST-VALID'");
	}

	@Test
	void policeUnitInsertRejectsUnknownProvinceCode() {
		assertThatThrownBy(() -> jdbc.update(
				"""
				INSERT INTO police_units (
				    id, code, name, unit_type, unit_level, province_code, ward_code,
				    location, is_active, created_at, updated_at
				) VALUES (
				    gen_random_uuid(), 'FK-TEST-BAD-PROVINCE', 'FK test', 'GENERAL_POLICE', 'WARD', '999999', NULL,
				    ST_SetSRID(ST_MakePoint(106.6979, 10.7720), 4326)::geography, FALSE, now(), now()
				)
				"""))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void policeUnitInsertRejectsWardThatBelongsToADifferentProvince() {
		// '7948' (Bến Thành) really exists, but not under province '1' (Hà Nội) — the composite FK
		// (province_code, ward_code) -> wards(province_code, code) must catch this, not just "ward exists".
		assertThatThrownBy(() -> jdbc.update(
				"""
				INSERT INTO police_units (
				    id, code, name, unit_type, unit_level, province_code, ward_code,
				    location, is_active, created_at, updated_at
				) VALUES (
				    gen_random_uuid(), 'FK-TEST-MISMATCHED-WARD', 'FK test', 'GENERAL_POLICE', 'WARD', '1', '7948',
				    ST_SetSRID(ST_MakePoint(106.6979, 10.7720), 4326)::geography, FALSE, now(), now()
				)
				"""))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	// --- Repository methods that broke under V28's INTEGER columns (operator/column type errors) ---

	@Test
	void findProvincialUnitMatchesByStringProvinceCode() {
		var provincial = policeUnitRepository.findProvincialUnit("12");
		assertThat(provincial).isPresent();
	}

	@Test
	void findActiveWardGeneralPoliceUnitMatchesByStringCodes() {
		var unit = policeUnitRepository.findActiveWardGeneralPoliceUnit("12", "7948");
		assertThat(unit).isPresent();
		assertThat(unit.get().id()).isEqualTo(UNIT_W7948);
	}

	@Test
	void listActiveInScopeFiltersByProvinceAndWard() {
		var units = policeUnitRepository.listActiveInScope("12", "7948");
		assertThat(units).extracting(u -> u.id()).contains(UNIT_W7948);
	}

	@Test
	void countAndFindForOfficerCombineAbacJurisdictionWithProvinceWardFilter() {
		// Exercises JurisdictionMatcher.sqlPredicate (WARD-scoped ABAC) and appendOfficerListFilters'
		// province/ward equality in the SAME query — the exact combination that 500'd in production.
		var wardOfficer = new CurrentUser(
				UUID.randomUUID(),
				"fk-test-ward-officer",
				AccountType.INTERNAL,
				List.of(RoleCode.DUTY_OFFICER),
				List.of(new Jurisdiction("WARD", "12", null, "7948", UNIT_W7948)));

		var filter = new InternalReportCaseListFilter(
				null, null, null, "12", "7948", null, null, null, null, false, null, false);

		long count = reportCaseRepository.countForOfficer(wardOfficer, filter);
		assertThat(count).isGreaterThanOrEqualTo(0L);

		var page = reportCaseRepository.findForOfficer(
				wardOfficer, filter, InternalReportCaseSortKey.REPORTED_AT, SortDirection.DESC, 0, 5);
		assertThat(page).isNotNull();
	}

	@Test
	void findEligibleDutyShiftsRunsWithoutOperatorTypeError() {
		assertThat(dispatchQueryRepository.findEligibleDutyShifts("12", "7948")).isNotNull();
	}

	// --- End-to-end insert path (this is the exact flow that 500'd on the EC2 deploy) ---

	@Test
	void submitReportCaseSucceedsEndToEnd() {
		UUID caseId = DispatchRoutingTestFixtures.submitCaseForWard7948(
				registerHandler,
				submitHandler,
				jwtDecoder,
				jwtAuthenticationConverter,
				jwtTokenService,
				"fk.regression.citizen",
				SUBMIT_CASE_DESCRIPTION);

		var stored = reportCaseRepository.requireById(caseId);
		assertThat(stored.provinceCode()).isEqualTo("12");
		assertThat(stored.wardCode()).isEqualTo("7948");
	}
}
