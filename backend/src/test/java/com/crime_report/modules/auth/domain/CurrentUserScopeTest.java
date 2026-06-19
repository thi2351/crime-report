package com.crime_report.modules.auth.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CurrentUserScopeTest {

	@Test
	void provinceCommanderDoesNotHaveScopeAll() {
		var user = new CurrentUser(
				UUID.randomUUID(),
				"commander.province.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.COMMANDER),
				List.of(new Jurisdiction("PROVINCE", "12", null, null, UUID.randomUUID())));

		assertThat(user.hasScopeAll()).isFalse();
	}

	@Test
	void nationalCommanderWithAllJurisdictionHasScopeAll() {
		var user = new CurrentUser(
				UUID.randomUUID(),
				"commander.national.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.COMMANDER),
				List.of(new Jurisdiction("ALL", null, null, null, null)));

		assertThat(user.hasScopeAll()).isTrue();
	}

	@Test
	void adminHasScopeAllWithoutJurisdictions() {
		var user = new CurrentUser(
				UUID.randomUUID(),
				"admin.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.ADMIN),
				List.of());

		assertThat(user.hasScopeAll()).isTrue();
	}
}
