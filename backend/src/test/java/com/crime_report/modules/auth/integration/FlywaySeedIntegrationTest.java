package com.crime_report.modules.auth.integration;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.docentities.repository.PermissionJpaRepository;
import com.crime_report.modules.auth.docentities.repository.RoleJpaRepository;
import com.crime_report.modules.auth.docentities.repository.UserJpaRepository;
import com.crime_report.modules.auth.service.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.assertj.core.api.Assertions.assertThat;

class FlywaySeedIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private LoginHandler loginHandler;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private RoleJpaRepository roleRepository;

    @Autowired
    private PermissionJpaRepository permissionRepository;

    @Autowired
    private UserJpaRepository userRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void seedContainsExpectedRolesAndPermissions() {
        assertThat(roleRepository.count()).isEqualTo(6);
        assertThat(permissionRepository.count()).isEqualTo(18);
    }

    @Test
    void seedContainsAllDemoUsers() {
        assertThat(userRepository.existsByUsername("citizen.demo")).isTrue();
        assertThat(userRepository.existsByUsername("officer.demo")).isTrue();
        assertThat(userRepository.existsByUsername("investigator.demo")).isTrue();
        assertThat(userRepository.existsByUsername("commander.ward.demo")).isTrue();
        assertThat(userRepository.existsByUsername("commander.province.demo")).isTrue();
        assertThat(userRepository.existsByUsername("commander.national.demo")).isTrue();
        assertThat(userRepository.existsByUsername("dispatcher.demo")).isTrue();
    }

    @Test
    void seedContainsPoliceUnits() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM police_units", Long.class);
        assertThat(count).isGreaterThanOrEqualTo(2L);
    }

    @Test
    void investigatorDemoJwtHasCorrectRoleAndWardJurisdiction() {
        var login = loginHandler.handle(new LoginCommand("investigator.demo", "Password123!"));
        var jwt = jwtDecoder.decode(login.accessToken());

        assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_ROLES)).containsExactly("INVESTIGATOR");
        assertThat((Object) jwt.getClaim(JwtTokenService.CLAIM_JURISDICTIONS)).isNotNull();

        var currentUser = jwtTokenService.fromJwt(jwt);
        assertThat(currentUser.jurisdictions()).hasSize(1);
        assertThat(currentUser.jurisdictions().get(0).scopeLevel()).isEqualTo("WARD");
        assertThat(currentUser.jurisdictions().get(0).provinceCode()).isEqualTo("12");
        assertThat(currentUser.jurisdictions().get(0).wardCode()).isEqualTo("7948");

        assertThat(login.user().scopeLevel()).isEqualTo("WARD");
    }

    @Test
    void provinceCommanderJwtHasCorrectScopeAndProfile() {
        var login = loginHandler.handle(new LoginCommand("commander.province.demo", "Password123!"));
        var jwt = jwtDecoder.decode(login.accessToken());

        assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_ROLES)).containsExactly("COMMANDER");
        assertThat((Object) jwt.getClaim(JwtTokenService.CLAIM_JURISDICTIONS)).isNotNull();

        var currentUser = jwtTokenService.fromJwt(jwt);
        assertThat(currentUser.jurisdictions()).hasSize(1);
        assertThat(currentUser.jurisdictions().get(0).scopeLevel()).isEqualTo("PROVINCE");
        assertThat(currentUser.jurisdictions().get(0).provinceCode()).isEqualTo("12");

        assertThat(login.user().scopeLevel()).isEqualTo("PROVINCE");
        assertThat(login.user().permissions()).contains("report_case:read", "dashboard:read");
    }

    @Test
    void dispatcherDemoJwtHasShiftReadAndNoAssign() {
        var login = loginHandler.handle(new LoginCommand("dispatcher.demo", "Password123!"));
        var jwt = jwtDecoder.decode(login.accessToken());

        assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_ROLES)).containsExactly("DISPATCHER");
        assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_PERMISSIONS)).doesNotContain("report_case:assign");
        assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_PERMISSIONS)).contains("unit_shift:read");
        assertThat(login.user().permissions()).doesNotContain("report_case:assign");
        assertThat(login.user().permissions()).contains("unit_shift:read");
    }

    @Test
    void nationalCommanderJwtHasAllScopeAndNationalProfile() {
        var login = loginHandler.handle(new LoginCommand("commander.national.demo", "Password123!"));
        var jwt = jwtDecoder.decode(login.accessToken());

        assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_ROLES)).containsExactly("COMMANDER");
        assertThat((Object) jwt.getClaim(JwtTokenService.CLAIM_JURISDICTIONS)).isNotNull();
        assertThat((Object) jwt.getClaim("scopeLevel")).isNull();

        var currentUser = jwtTokenService.fromJwt(jwt);
        assertThat(currentUser.jurisdictions()).hasSize(1);
        assertThat(currentUser.jurisdictions().get(0).scopeLevel()).isEqualTo("ALL");

        assertThat(login.user().scopeLevel()).isEqualTo("NATIONAL");
        assertThat(login.user().jurisdictionIds()).isEmpty();
    }
}
