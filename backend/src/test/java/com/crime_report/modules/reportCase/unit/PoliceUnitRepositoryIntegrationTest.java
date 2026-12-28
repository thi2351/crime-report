package com.crime_report.modules.reportCase.unit;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.unit.GetInternalPoliceUnitsQueryHandler;
import com.crime_report.modules.reportCase.unit.UnitLevel;
import com.crime_report.modules.reportCase.unit.UnitType;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PoliceUnitRepositoryIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_P12 = UUID.fromString("f0000001-0000-4000-8000-000000000002");
	private static final UUID UNIT_PA05 = UUID.fromString("f0000001-0000-4000-8000-000000000006");

	@Autowired
	private PoliceUnitJdbcRepository policeUnitRepository;

	@Autowired
	private GetInternalPoliceUnitsQueryHandler listPoliceUnitsHandler;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Test
	void findActiveWardGeneralPoliceUnit_returnsW7948ForBenThanh() {
		var unit = policeUnitRepository.findActiveWardGeneralPoliceUnit("12", "7948");

		assertThat(unit).isPresent();
		assertThat(unit.get().id()).isEqualTo(UNIT_W7948);
		assertThat(unit.get().code()).isEqualTo("UNIT-W7948");
		assertThat(unit.get().unitLevel()).isEqualTo(UnitLevel.WARD);
		assertThat(unit.get().unitType()).isEqualTo(UnitType.GENERAL_POLICE);
		assertThat(unit.get().parentUnitId()).isEqualTo(UNIT_P12);
	}

	@Test
	void findProvincialUnit_returnsCatpNotInvestigationOffices() {
		var unit = policeUnitRepository.findProvincialUnit("12");

		assertThat(unit).isPresent();
		assertThat(unit.get().code()).isEqualTo("UNIT-P12");
		assertThat(unit.get().unitLevel()).isEqualTo(UnitLevel.PROVINCE);
		assertThat(unit.get().unitType()).isEqualTo(UnitType.GENERAL_POLICE);
	}

	@Test
	void internalPoliceUnitsList_includesPa05TaxonomyFields() {
		authenticate("commander.province.demo");

		var units = listPoliceUnitsHandler.handle("12", null);

		var pa05 = units.stream()
				.filter(u -> u.id().equals(UNIT_PA05))
				.findFirst()
				.orElseThrow();

		assertThat(pa05.code()).isEqualTo("UNIT-PA05");
		assertThat(pa05.unitLevel()).isEqualTo(UnitLevel.PROVINCE);
		assertThat(pa05.unitType()).isEqualTo(UnitType.INVESTIGATION_OFFICE);
		assertThat(pa05.parentUnitId()).isEqualTo(UNIT_P12);
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}
}
