package com.crime_report.modules.auth.integration;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RefreshTokenHandler;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthModuleIntegrationTest extends AbstractPostgresIntegrationTest {

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private RefreshTokenHandler refreshTokenHandler;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Test
	void registerLoginRefreshAndParseJwt() {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"auth.test.user", "auth.test@demo.local"));

		assertThat(registered.accessToken()).isNotBlank();
		assertThat(registered.refreshToken()).isNotBlank();
		assertThat(registered.user().roles()).containsExactly("CITIZEN");

		var jwt = jwtDecoder.decode(registered.accessToken());
		assertThat(jwt.getClaimAsString(JwtTokenService.CLAIM_TOKEN_TYPE))
				.isEqualTo(JwtTokenService.TOKEN_TYPE_ACCESS);
		assertThat(jwt.getClaimAsString(JwtTokenService.CLAIM_ACCOUNT_TYPE)).isEqualTo("citizen");

		var loggedIn = loginHandler.handle(new LoginCommand("auth.test.user", "Password123!"));
		assertThat(loggedIn.accessToken()).isNotBlank();

		var refreshed = refreshTokenHandler.handle(registered.refreshToken());
		assertThat(refreshed.accessToken()).isNotBlank();
		assertThat(refreshed.refreshToken()).isNull();

		var currentUser = jwtTokenService.fromJwt(jwtDecoder.decode(refreshed.accessToken()));
		assertThat(currentUser.username()).isEqualTo("auth.test.user");
		assertThat(currentUser.roles()).extracting(Enum::name).contains("CITIZEN");
	}

	@Test
	void loginWithWrongPasswordFails() {
		registerHandler.handle(CitizenTestFixtures.registerCommand(
				"auth.bad.password", "bad@demo.local"));

		assertThatThrownBy(() -> loginHandler.handle(new LoginCommand("auth.bad.password", "WrongPassword!")))
				.isInstanceOf(ValidatorException.class)
				.extracting(ex -> ((ValidatorException) ex).getErrors().get(0).message())
				.isEqualTo("Invalid username or password.");
	}
}
