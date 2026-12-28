package com.crime_report.modules.reportCase.lifecycle;

import java.time.Instant;
import java.util.UUID;

public record ReportCaseWithCategoryRow(
		ReportCaseRow reportCase,
		String categoryCode,
		String categoryName,
		String primaryOfficerUsername,
		String handlingUnitName,
		String receivingUnitName) {

	public ReportCaseWithCategoryRow(ReportCaseRow reportCase, String categoryCode, String categoryName) {
		this(reportCase, categoryCode, categoryName, null, null, null);
	}

	public UUID id() {
		return reportCase.id();
	}

	public Instant reportedAt() {
		return reportCase.reportedAt();
	}
}
