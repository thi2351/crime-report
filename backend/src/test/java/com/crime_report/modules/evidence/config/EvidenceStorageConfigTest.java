package com.crime_report.modules.evidence.config;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.service.LocalEvidenceStorageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class EvidenceStorageConfigTest extends AbstractPostgresIntegrationTest {

	@Autowired
	EvidenceStorageService evidenceStorageService;

	@Test
	void testProfile_wiresLocalImplementation() {
		assertThat(evidenceStorageService).isInstanceOf(LocalEvidenceStorageService.class);
		assertThat(evidenceStorageService.locationLabel()).isEqualTo("local");
	}
}
