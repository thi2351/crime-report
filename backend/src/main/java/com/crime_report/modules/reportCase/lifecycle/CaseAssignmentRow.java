package com.crime_report.modules.reportCase.lifecycle;

import java.time.Instant;
import java.util.UUID;

public record CaseAssignmentRow(
		UUID id,
		UUID caseId,
		UUID userId,
		String username,
		CaseAssignmentRole role,
		UUID addedByUserId,
		String addedByUsername,
		Instant createdAt) {
}
