package com.crime_report.modules.evidence.config;

import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.service.LocalEvidenceStorageService;
import com.crime_report.testsupport.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class EvidenceStorageConfigTest {

	@Autowired
	EvidenceStorageService evidenceStorageService;

	@Test
	void testProfile_wiresLocalImplementation() {
		assertThat(evidenceStorageService).isInstanceOf(LocalEvidenceStorageService.class);
		assertThat(evidenceStorageService.locationLabel()).isEqualTo("local");
	}
}
