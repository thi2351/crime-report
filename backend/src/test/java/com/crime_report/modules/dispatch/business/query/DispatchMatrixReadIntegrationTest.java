package com.crime_report.modules.dispatch.business.query;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.dispatch.business.query.GetDispatchMatrixQuery;
import com.crime_report.modules.dispatch.business.query.GetDispatchMatrixQueryHandler;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DispatchMatrixReadIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W2572 = UUID.fromString("f0000001-0000-4000-8000-000000000003");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private GetDispatchMatrixQueryHandler queryHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@AfterEach
	void tearDown() {
		TestSecurityContext.clear();
	}

	@Test
	void unitMemberGetsActiveOfficersWithLoad() {
		authenticate("officer.demo");
		var matrix = queryHandler.handle(new GetDispatchMatrixQuery(UNIT_W7948, null));
		assertThat(matrix.unitId()).isEqualTo(UNIT_W7948);
		assertThat(matrix.unitName()).isNotBlank();
		assertThat(matrix.at()).isNotNull();
		assertThat(matrix.officers()).hasSizeGreaterThanOrEqualTo(2);
		assertThat(matrix.officers()).allSatisfy(officer -> {
			assertThat(officer.activeNow()).isTrue();
			assertThat(officer.shiftId()).isNotNull();
			assertThat(officer.displayName()).isNotBlank();
			assertThat(officer.openCaseCount()).isGreaterThanOrEqualTo(0);
		});
	}

	@Test
	void atOutsideShiftWindowReturnsEmptyOfficers() {
		authenticate("officer.demo");
		var matrix = queryHandler.handle(new GetDispatchMatrixQuery(
				UNIT_W7948, Instant.parse("2025-01-01T00:00:00Z")));
		assertThat(matrix.officers()).isEmpty();
	}

	@Test
	void crossUnitOfficerGetsForbidden() {
		authenticate("officer.banco");
		assertThatThrownBy(() -> queryHandler.handle(new GetDispatchMatrixQuery(UNIT_W7948, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void commanderInScopeCanReadMatrix() {
		authenticate("commander.ward.demo");
		var matrix = queryHandler.handle(new GetDispatchMatrixQuery(UNIT_W7948, null));
		assertThat(matrix.officers()).isNotEmpty();
	}

	@Test
	void commanderOutOfScopeGetsForbidden() {
		authenticate("commander.ward.demo");
		assertThatThrownBy(() -> queryHandler.handle(new GetDispatchMatrixQuery(UNIT_W2572, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.FORBIDDEN));
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}
}
