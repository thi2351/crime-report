package com.crime_report.modules.dispatch.business.query;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.assertj.core.api.Assertions.assertThat;

class DutyShiftMeIntegrationTest extends AbstractPostgresIntegrationTest {

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private GetMyDutyShiftQueryHandler queryHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Test
	void onDutyOfficerReturnsActiveShift() {
		authenticate("officer.demo");
		var response = queryHandler.handle();
		assertThat(response.onDuty()).isTrue();
		assertThat(response.unitId()).isNotNull();
		assertThat(response.unitName()).isNotBlank();
		assertThat(response.shiftEndsAt()).isNotNull();
	}

	@Test
	void offDutyInternalUserReturnsNoShift() {
		authenticate("commander.ward.demo");
		var response = queryHandler.handle();
		assertThat(response.onDuty()).isFalse();
		assertThat(response.unitId()).isNull();
		assertThat(response.unitName()).isNull();
		assertThat(response.shiftEndsAt()).isNull();
	}

	private static final java.util.UUID UNIT_PA05_CYBER =
			java.util.UUID.fromString("f0000001-0000-4000-8000-000000000006");

	@Test
	void onDutyInvestigatorAtSpecializedUnit() {
		authenticate("investigator.p12.cyber");
		var response = queryHandler.handle();
		assertThat(response.onDuty()).isTrue();
		assertThat(response.unitId()).isEqualTo(UNIT_PA05_CYBER);
		assertThat(response.wardCode()).isNull();
		assertThat(response.shiftEndsAt()).isNotNull();
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}
}
