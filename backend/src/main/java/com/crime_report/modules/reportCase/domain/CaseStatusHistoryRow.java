package com.crime_report.modules.reportCase.domain;

import java.time.Instant;
import java.util.UUID;

public record CaseStatusHistoryRow(
		UUID id,
		UUID caseId,
		String fromStatus,
		String toStatus,
		String reason,
		Instant changedAt) {
}
