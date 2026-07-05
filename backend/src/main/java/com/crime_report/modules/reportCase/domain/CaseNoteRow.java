package com.crime_report.modules.reportCase.domain;

import java.time.Instant;
import java.util.UUID;

public record CaseNoteRow(
		UUID id,
		UUID caseId,
		UUID createdBy,
		Instant createdAt) {
}
