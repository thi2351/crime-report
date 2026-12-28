package com.crime_report.modules.dispatch.docentities;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.service.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DispatchMatrixSeedIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_P12 = UUID.fromString("f0000001-0000-4000-8000-000000000002");

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Test
	void dutyShiftsTableIsSeeded() {
		Long count = jdbc.queryForObject("SELECT COUNT(*) FROM duty_shifts", Long.class);
		assertThat(count).isGreaterThanOrEqualTo(3L);
	}

	@Test
	void ward7948HasFourActiveInvestigators() {
		Long count = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM duty_shifts
				WHERE role_on_duty = 'INVESTIGATOR'
				  AND ward_code = '7948'
				  AND starts_at <= CURRENT_TIMESTAMP
				  AND CURRENT_TIMESTAMP < ends_at
				""",
				Long.class);
		assertThat(count).isGreaterThanOrEqualTo(4L);
	}

	@Test
	void ward7948HasAtLeastTwoActiveDutyOfficers() {
		Long count = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM duty_shifts
				WHERE role_on_duty = 'DUTY_OFFICER'
				  AND ward_code = '7948'
				  AND starts_at <= CURRENT_TIMESTAMP
				  AND CURRENT_TIMESTAMP < ends_at
				""",
				Long.class);
		assertThat(count).isGreaterThanOrEqualTo(2L);
	}

	@Test
	void provinceHasAtLeastThreeActiveWardGeneralPoliceUnits() {
		Long count = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM police_units
				WHERE unit_type = 'GENERAL_POLICE'
				  AND unit_level = 'WARD'
				  AND province_code = '12'
				  AND is_active = TRUE
				  AND ward_code IS NOT NULL
				""",
				Long.class);
		assertThat(count).isGreaterThanOrEqualTo(3L);
	}

	@Test
	void pa05IsLinkedToCyberCategory() {
		Long count = jdbc.queryForObject(
				"""
				SELECT COUNT(*)
				FROM police_unit_crime_categories pucc
				INNER JOIN police_units pu ON pu.id = pucc.unit_id
				INNER JOIN crime_categories cc ON cc.id = pucc.category_id
				WHERE pu.code = 'UNIT-PA05'
				  AND pu.unit_type = 'INVESTIGATION_OFFICE'
				  AND cc.code = 'CYBER'
				""",
				Long.class);
		assertThat(count).isEqualTo(1L);
	}

	@Test
	void wardUnitsHaveProvincialParentUnit() {
		UUID parentUnitId = jdbc.queryForObject(
				"""
				SELECT parent_unit_id FROM police_units WHERE code = 'UNIT-W7948'
				""",
				UUID.class);
		assertThat(parentUnitId).isEqualTo(UNIT_P12);
	}

	@Test
	void officerDemoJwtIncludesUnitW7948() {
		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));
		var jwt = jwtDecoder.decode(login.accessToken());
		var currentUser = jwtTokenService.fromJwt(jwt);

		assertThat(currentUser.jurisdictions()).hasSize(1);
		assertThat(currentUser.jurisdictions().get(0).unitId()).isEqualTo(UNIT_W7948);

		@SuppressWarnings("unchecked")
		List<Map<String, Object>> rawJurisdictions = jwt.getClaim(JwtTokenService.CLAIM_JURISDICTIONS);
		assertThat(rawJurisdictions).hasSize(1);
		assertThat(rawJurisdictions.get(0).get("unit_id")).isEqualTo(UNIT_W7948.toString());
	}
}
