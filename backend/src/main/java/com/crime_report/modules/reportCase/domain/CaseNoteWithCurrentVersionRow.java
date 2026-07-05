package com.crime_report.modules.reportCase.domain;

import java.time.Instant;
import java.util.UUID;

/** Note header joined with its latest version for list views. */
public record CaseNoteWithCurrentVersionRow(
		UUID noteId,
		UUID caseId,
		UUID createdBy,
		Instant createdAt,
		int currentVersion,
		String bodyHtml,
		UUID editedBy,
		String editedByUsername,
		Instant editedAt) {
}
