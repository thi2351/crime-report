package com.crime_report.modules.reportCase.webModels;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** {@code fromStatus} and {@code toStatus} are raw status codes, set only for STATUS_CHANGED. */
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
		List<DetailItem> details,
		String fromStatus,
		String toStatus) {

	public CaseEventView withStatusCodes(String fromStatus, String toStatus) {
		return new CaseEventView(
				id, caseId, eventType, title, description, actorName, actorRole, createdAt,
				icon, severity, details, fromStatus, toStatus);
	}

	public record DetailItem(String label, Object value) {
	}
}
