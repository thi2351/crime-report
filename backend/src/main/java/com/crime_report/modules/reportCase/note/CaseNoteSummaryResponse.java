package com.crime_report.modules.reportCase.note;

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
