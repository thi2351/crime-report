package com.crime_report.modules.reportCase.domain;

import java.time.Instant;
import java.util.UUID;

public record ReportCaseWithCategoryRow(
		ReportCaseRow reportCase,
		String categoryCode,
		String categoryName,
		String assignedOfficerUsername,
		String assignedUnitName) {

	public ReportCaseWithCategoryRow(ReportCaseRow reportCase, String categoryCode, String categoryName) {
		this(reportCase, categoryCode, categoryName, null, null);
	}

	public UUID id() {
		return reportCase.id();
	}

	public Instant reportedAt() {
		return reportCase.reportedAt();
	}
}
