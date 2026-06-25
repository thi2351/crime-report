package com.crime_report.modules.dispatch;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.testsupport.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class DispatchMatrixSeedIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");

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
	void ward7948HasFourActiveInvestigatorsByDesk() {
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
	void provinceHasAtLeastThreeActiveWardPoliceUnits() {
		Long count = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM police_units
				WHERE unit_type = 'WARD_POLICE'
				  AND province_code = '12'
				  AND is_active = TRUE
				  AND ward_code IS NOT NULL
				""",
				Long.class);
		assertThat(count).isGreaterThanOrEqualTo(3L);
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
