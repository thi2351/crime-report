package com.crime_report.modules.reportCase.domain;

import java.time.Instant;
import java.util.UUID;

public record CaseNoteVersionRow(
		UUID id,
		UUID noteId,
		int version,
		String bodyHtml,
		UUID editedBy,
		Instant editedAt) {
}
