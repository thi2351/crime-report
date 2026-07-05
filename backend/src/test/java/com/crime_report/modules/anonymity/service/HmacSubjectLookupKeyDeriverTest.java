package com.crime_report.modules.anonymity.service;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class HmacSubjectLookupKeyDeriverTest {

	private static final UUID USER_A = UUID.fromString("b0000001-0000-4000-8000-000000000001");
	private static final UUID USER_B = UUID.fromString("b0000002-0000-4000-8000-000000000002");

	@Test
	void producesStableKeyForSameUserAndPepper() {
		var deriver = deriverWithPepper("pepper-one");
		assertThat(deriver.compute(USER_A)).isEqualTo(deriver.compute(USER_A));
	}

	@Test
	void differentUserIdYieldsDifferentKey() {
		var deriver = deriverWithPepper("pepper-one");
		assertThat(deriver.compute(USER_A)).isNotEqualTo(deriver.compute(USER_B));
	}

	@Test
	void differentPepperYieldsDifferentKey() {
		var deriverA = deriverWithPepper("pepper-a");
		var deriverB = deriverWithPepper("pepper-b");
		assertThat(deriverA.compute(USER_A)).isNotEqualTo(deriverB.compute(USER_A));
	}

	@Test
	void doesNotUseStubPrefix() {
		var deriver = deriverWithPepper("pepper-one");
		assertThat(deriver.compute(USER_A)).doesNotStartWith(StubSubjectLookupKeyDeriver.PREFIX);
	}

	private static HmacSubjectLookupKeyDeriver deriverWithPepper(String pepper) {
		var properties = new AnonymityProperties();
		properties.setSubjectLookupPepper(pepper);
		return new HmacSubjectLookupKeyDeriver(properties);
	}
}
