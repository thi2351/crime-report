package com.crime_report.modules.reportCase.webModels;

import java.time.Instant;
import java.util.UUID;

public record CaseNoteSummaryResponse(
		UUID id,
		UUID caseId,
		int currentVersion,
		String bodyHtml,
		String editedByUsername,
		Instant editedAt,
		Instant createdAt) {
}
