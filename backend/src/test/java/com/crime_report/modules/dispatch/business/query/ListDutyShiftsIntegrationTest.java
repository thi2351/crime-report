package com.crime_report.modules.dispatch.business.query;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ListDutyShiftsIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W2572 = UUID.fromString("f0000001-0000-4000-8000-000000000003");
	private static final UUID INVESTIGATOR_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000003");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private ListDutyShiftsQueryHandler listHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@AfterEach
	void tearDown() {
		TestSecurityContext.clear();
	}

	@Test
	void unitMemberCanListOwnUnitRoster() {
		authenticate("officer.demo");
		var shifts = listHandler.handle(new ListDutyShiftsQuery(UNIT_W7948, null, null, null, null, null));
		assertThat(shifts).hasSizeGreaterThanOrEqualTo(3);
		assertThat(shifts).allSatisfy(shift -> {
			assertThat(shift.unitId()).isEqualTo(UNIT_W7948);
			assertThat(shift.id()).isNotNull();
			assertThat(shift.userId()).isNotNull();
			assertThat(shift.officerDisplayName()).isNotBlank();
			assertThat(shift.roleOnDuty()).isIn("DUTY_OFFICER", "INVESTIGATOR");
		});
	}

	@Test
	void crossUnitOfficerGetsForbidden() {
		authenticate("officer.banco");
		assertThatThrownBy(() -> listHandler.handle(new ListDutyShiftsQuery(UNIT_W7948, null, null, null, null, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void commanderInScopeCanListUnitRoster() {
		authenticate("commander.ward.demo");
		var shifts = listHandler.handle(new ListDutyShiftsQuery(UNIT_W7948, null, null, null, null, null));
		assertThat(shifts).isNotEmpty();
	}

	@Test
	void commanderOutOfScopeGetsForbidden() {
		authenticate("commander.ward.demo");
		assertThatThrownBy(() -> listHandler.handle(new ListDutyShiftsQuery(UNIT_W2572, null, null, null, null, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void adminCanListAnyUnitRoster() {
		authenticate("admin.demo");
		var shifts = listHandler.handle(new ListDutyShiftsQuery(UNIT_W2572, null, null, null, null, null));
		assertThat(shifts).isNotEmpty();
	}

	@Test
	void activeOnlyReturnsCurrentlyActiveShifts() {
		authenticate("officer.demo");
		var shifts = listHandler.handle(new ListDutyShiftsQuery(UNIT_W7948, null, null, null, true, null));
		assertThat(shifts).isNotEmpty();
		assertThat(shifts).allSatisfy(shift -> assertThat(shift.activeNow()).isTrue());
	}

	@Test
	void userIdFilterReturnsColleagueShiftsInViewableUnit() {
		authenticate("officer.demo");
		var shifts = listHandler.handle(new ListDutyShiftsQuery(null, INVESTIGATOR_DEMO_ID, null, null, null, null));
		assertThat(shifts).isNotEmpty();
		assertThat(shifts).allSatisfy(shift -> assertThat(shift.userId()).isEqualTo(INVESTIGATOR_DEMO_ID));
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}
}
