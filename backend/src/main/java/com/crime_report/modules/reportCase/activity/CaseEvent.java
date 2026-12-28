package com.crime_report.modules.reportCase.activity;

import java.time.Instant;
import java.util.UUID;

public record CaseEvent(
		UUID id,
		UUID caseId,
		CaseActivityEventType eventType,
		CaseActivityActorKind actorKind,
		UUID actorUserId,
		UUID actorUnitId,
		String actorRole,
		String actorLabel,
		CaseEventSource source,
		CaseEventSeverity severity,
		String summary,
		String payloadJson,
		String previousStateJson,
		String newStateJson,
		CaseActivityVisibility visibility,
		boolean visibleToCaseTeam,
		Instant createdAt) {
}
