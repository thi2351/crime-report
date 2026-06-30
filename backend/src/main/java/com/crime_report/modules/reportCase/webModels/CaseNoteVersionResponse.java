package com.crime_report.modules.reportCase.webModels;

import java.time.Instant;
import java.util.UUID;

public record CaseNoteVersionResponse(
		int version,
		String bodyHtml,
		UUID editedBy,
		String editedByUsername,
		Instant editedAt) {
}
