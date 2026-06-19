package com.crime_report.modules.reportCase.webModels;

import java.time.Instant;

public record InternalStatusHistoryEntry(
		String fromStatus,
		String toStatus,
		String reason,
		Instant changedAt) {
}
