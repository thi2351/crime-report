package com.crime_report.modules.anonymity.service;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StubSubjectLookupKeyDeriverTest {

	private final StubSubjectLookupKeyDeriver deriver = new StubSubjectLookupKeyDeriver();

	@Test
	void producesStableKeyForUser() {
		UUID userId = UUID.fromString("b0000001-0000-4000-8000-000000000001");
		assertThat(deriver.compute(userId)).isEqualTo("stub-subject:" + userId);
	}
}
