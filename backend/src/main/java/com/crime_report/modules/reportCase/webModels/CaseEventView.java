package com.crime_report.modules.reportCase.webModels;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CaseEventView(
		UUID id,
		UUID caseId,
		String eventType,
		String title,
		String description,
		String actorName,
		String actorRole,
		Instant createdAt,
		String icon,
		String severity,
		List<DetailItem> details) {

	public record DetailItem(String label, Object value) {
	}
}
