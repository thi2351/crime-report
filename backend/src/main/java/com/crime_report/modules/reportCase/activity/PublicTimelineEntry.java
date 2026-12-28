package com.crime_report.modules.reportCase.activity;

import com.crime_report.modules.reportCase.lifecycle.PublicCaseStatus;
import java.time.Instant;

public record PublicTimelineEntry(
		PublicCaseStatus publicStatus,
		String message,
		Instant changedAt) {
}
