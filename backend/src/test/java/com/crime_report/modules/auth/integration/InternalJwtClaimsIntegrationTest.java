package com.crime_report.modules.auth.integration;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RefreshTokenHandler;
import com.crime_report.modules.auth.service.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class InternalJwtClaimsIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID COMMANDER_ROLE_ID = UUID.fromString("a0000001-0000-4000-8000-000000000005");
	private static final String PASSWORD_HASH =
			"$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6";

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private RefreshTokenHandler refreshTokenHandler;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void dutyOfficerJwtIncludesRolesPermissionsAndJurisdictions() {
		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));
		var jwt = jwtDecoder.decode(login.accessToken());

		assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_ROLES)).containsExactly("DUTY_OFFICER");
		assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_PERMISSIONS)).contains("report_case:read", "unit_shift:read");
		assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_PERMISSIONS)).doesNotContain("unit_shift:modify");
		assertThat((Object) jwt.getClaim(JwtTokenService.CLAIM_JURISDICTIONS)).isNotNull();
		java.util.List<java.util.Map<String, Object>> jurisdictions = jwt.getClaim(JwtTokenService.CLAIM_JURISDICTIONS);
		assertThat(jurisdictions.get(0)).doesNotContainKey("district_code");
		assertThat((Object) jwt.getClaim("scopeLevel")).isNull();

		var currentUser = jwtTokenService.fromJwt(jwt);
		assertThat(currentUser.roles()).extracting(Enum::name).contains("DUTY_OFFICER");
		assertThat(currentUser.jurisdictions()).hasSize(1);
		assertThat(currentUser.jurisdictions().get(0).scopeLevel()).isEqualTo("WARD");
	}

	@Test
	void dutyOfficerProfileExposesScopeLevel() {
		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));

		assertThat(login.user().permissions()).contains("report_case:read", "unit_shift:read");
		assertThat(login.user().permissions()).doesNotContain("unit_shift:modify");
		assertThat(login.user().scopeLevel()).isEqualTo("WARD");
		assertThat(login.user().jurisdictionIds()).containsExactly("f0000001-0000-4000-8000-000000000001");
	}

	@Test
	void provinceCommanderProfileUsesScopeLevel() {
		insertInternalUser(
				UUID.fromString("b0000001-0000-4000-8000-000000000010"),
				"commander.province.test",
				COMMANDER_ROLE_ID,
				UUID.fromString("c0000001-0000-4000-8000-000000000010"),
				"PROVINCE",
				"12",
				null,
				UUID.fromString("f0000001-0000-4000-8000-000000000002"));

		var login = loginHandler.handle(new LoginCommand("commander.province.test", "Password123!"));

		assertThat(login.user().scopeLevel()).isEqualTo("PROVINCE");
		assertThat(login.user().jurisdictionIds())
				.containsExactly("f0000001-0000-4000-8000-000000000002");
	}

	@Test
	void nationalCommanderProfileMapsAllToNational() {
		insertInternalUser(
				UUID.fromString("b0000001-0000-4000-8000-000000000011"),
				"commander.national.test",
				COMMANDER_ROLE_ID,
				UUID.fromString("c0000001-0000-4000-8000-000000000011"),
				"ALL",
				null,
				null,
				null);

		var login = loginHandler.handle(new LoginCommand("commander.national.test", "Password123!"));

		assertThat(login.user().scopeLevel()).isEqualTo("NATIONAL");
		assertThat(login.user().jurisdictionIds()).isEmpty();
	}

	@Test
	void commanderJwtIncludesUnitShiftReadAndModify() {
		var login = loginHandler.handle(new LoginCommand("commander.ward.demo", "Password123!"));
		var jwt = jwtDecoder.decode(login.accessToken());

		assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_PERMISSIONS))
				.contains("unit_shift:read", "unit_shift:modify");
	}

	@Test
	void investigatorJwtIncludesUnitShiftReadOnly() {
		var login = loginHandler.handle(new LoginCommand("investigator.demo", "Password123!"));
		var jwt = jwtDecoder.decode(login.accessToken());

		assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_PERMISSIONS)).contains("unit_shift:read");
		assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_PERMISSIONS)).doesNotContain("unit_shift:modify");
	}

	@Test
	void refreshAccessTokenPreservesJurisdictionClaims() {
		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));
		var refreshed = refreshTokenHandler.handle(login.refreshToken());
		var jwt = jwtDecoder.decode(refreshed.accessToken());

		assertThat((Object) jwt.getClaim(JwtTokenService.CLAIM_JURISDICTIONS)).isNotNull();
		assertThat((Object) jwt.getClaim("scopeLevel")).isNull();
	}

	private void insertInternalUser(
			UUID userId,
			String username,
			UUID roleId,
			UUID jurisdictionId,
			String scopeLevel,
			String provinceCode,
			String wardCode,
			UUID unitId) {
		jdbc.update(
				"""
				INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at)
				VALUES (?, ?, ?, ?, 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
				""",
				userId,
				username,
				username + "@demo.local",
				PASSWORD_HASH);
		jdbc.update("INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)", userId, roleId);
		jdbc.update(
				"""
				INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at)
				VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
				""",
				jurisdictionId,
				userId,
				scopeLevel,
				provinceCode,
				wardCode,
				unitId);
	}
}
