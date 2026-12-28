package com.crime_report.modules.reportCase.lifecycle;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PublicStatusMapperTest {

	@Test
	void mapsNewToReceived() {
		assertThat(PublicStatusMapper.toPublic(InternalCaseStatus.NEW)).isEqualTo(PublicCaseStatus.RECEIVED);
	}

	@Test
	void rejectsInvalidTransition() {
		assertThatThrownBy(() -> CaseStatusTransition.validate(InternalCaseStatus.NEW, InternalCaseStatus.RESOLVED))
				.isInstanceOf(IllegalStateException.class);
	}
}
