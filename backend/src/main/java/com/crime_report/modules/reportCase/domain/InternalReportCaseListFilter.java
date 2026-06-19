package com.crime_report.modules.reportCase.domain;

import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;

import java.time.Instant;

/**
 * Officer-facing list filters from query params. Jurisdiction is enforced separately via JWT ABAC.
 */
public record InternalReportCaseListFilter(
		InternalCaseStatus status,
		UrgencyLevel urgencyLevel,
		String categoryCode,
		Instant reportedFrom,
		Instant reportedTo) {
}
