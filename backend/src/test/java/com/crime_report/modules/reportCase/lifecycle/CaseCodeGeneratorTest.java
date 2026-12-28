package com.crime_report.modules.reportCase.lifecycle;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CaseCodeGeneratorTest {

	@Test
	void nextCaseCodeUsesRandomNonSequentialFormat() {
		CaseCodeGenerator generator = new CaseCodeGenerator();
		Set<String> generated = new HashSet<>();

		for (int i = 0; i < 200; i++) {
			String caseCode = generator.nextCaseCode();
			assertThat(caseCode).matches("CASE-\\d{4}-[0-9A-Z]{8}");
			generated.add(caseCode);
		}

		assertThat(generated).hasSize(200);
	}
}
