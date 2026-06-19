package com.crime_report.modules.auth.service;

import com.crime_report.modules.auth.domain.Jurisdiction;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JurisdictionMatcherTest {

	@Test
	void allScopeMatchesAnyLocation() {
		var jurisdiction = new Jurisdiction("ALL", null, null, null, null);

		assertThat(JurisdictionMatcher.matches(jurisdiction, "12", "7948")).isTrue();
		assertThat(JurisdictionMatcher.matches(jurisdiction, "11", "267")).isTrue();
	}

	@Test
	void provinceScopeMatchesAllWardsInProvince() {
		var jurisdiction = new Jurisdiction("PROVINCE", "12", null, null, UUID.randomUUID());

		assertThat(JurisdictionMatcher.matches(jurisdiction, "12", "7948")).isTrue();
		assertThat(JurisdictionMatcher.matches(jurisdiction, "12", "2572")).isTrue();
		assertThat(JurisdictionMatcher.matches(jurisdiction, "11", "267")).isFalse();
	}

	@Test
	void wardScopeMatchesSingleWard() {
		var jurisdiction = new Jurisdiction("WARD", "12", null, "7948", UUID.randomUUID());

		assertThat(JurisdictionMatcher.matches(jurisdiction, "12", "7948")).isTrue();
		assertThat(JurisdictionMatcher.matches(jurisdiction, "12", "2572")).isFalse();
		assertThat(JurisdictionMatcher.matches(jurisdiction, "11", "7948")).isFalse();
	}

	@Test
	void wardScopeNullWardMatchesAnyWardInProvince() {
		var jurisdiction = new Jurisdiction("WARD", "12", null, null, null);

		assertThat(JurisdictionMatcher.matches(jurisdiction, "12", "7948")).isTrue();
		assertThat(JurisdictionMatcher.matches(jurisdiction, "12", "267")).isTrue();
		assertThat(JurisdictionMatcher.matches(jurisdiction, "11", "7948")).isFalse();
	}
}
