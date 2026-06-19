package com.crime_report.modules.reportCase.webModels;

import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AC3 guard: officer-facing case DTOs must never expose reporter PII. Reporter contact is
 * obtainable only via the audited decrypt endpoint. The top-level `location`/`description` fields
 * are the case incident's own data, not the reporter's.
 */
class InternalReportCaseDtoSafetyTest {

	private static final List<String> FORBIDDEN =
			List.of("fullname", "phonenumber", "email", "address", "reporter", "citizen");

	@Test
	void internalDetailResponseExposesNoReporterPii() {
		assertNoReporterPii(InternalReportCaseDetailResponse.class);
	}

	@Test
	void internalSummaryResponseExposesNoReporterPii() {
		assertNoReporterPii(InternalReportCaseSummaryResponse.class);
	}

	private static void assertNoReporterPii(Class<?> dtoType) {
		List<String> names = Arrays.stream(dtoType.getRecordComponents())
				.map(RecordComponent::getName)
				.map(name -> name.toLowerCase(java.util.Locale.ROOT))
				.toList();
		for (String forbidden : FORBIDDEN) {
			assertThat(names)
					.as("%s must not expose a reporter-PII field containing '%s'",
							dtoType.getSimpleName(), forbidden)
					.noneMatch(name -> name.contains(forbidden));
		}
	}
}
