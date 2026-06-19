package com.crime_report.modules.reportCase.domain;

import java.time.Instant;
import java.util.UUID;

public record ReportCaseWithCategoryRow(
		ReportCaseRow reportCase,
		String categoryCode,
		String categoryName) {

	public UUID id() {
		return reportCase.id();
	}

	public Instant reportedAt() {
		return reportCase.reportedAt();
	}
}
