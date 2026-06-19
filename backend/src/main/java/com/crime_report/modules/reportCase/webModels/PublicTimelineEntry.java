package com.crime_report.modules.reportCase.webModels;

import com.crime_report.modules.reportCase.domain.PublicCaseStatus;

import java.time.Instant;

public record PublicTimelineEntry(
		PublicCaseStatus publicStatus,
		String message,
		Instant changedAt) {
}
