package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.reportCase.domain.CaseActivityActorKind;
import com.crime_report.modules.reportCase.domain.CaseActivityEventType;
import com.crime_report.modules.reportCase.domain.CaseActivityVisibility;
import com.crime_report.modules.reportCase.domain.CaseEventSeverity;
import com.crime_report.modules.reportCase.domain.CaseEventSource;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record CaseEventCommand(
		UUID caseId,
		CaseActivityEventType eventType,
		CaseActivityActorKind actorKind,
		UUID actorUserId,
		UUID actorUnitId,
		String actorLabel,
		CaseEventSource source,
		CaseEventSeverity severity,
		String summary,
		Map<String, Object> payload,
		Map<String, Object> previousState,
		Map<String, Object> newState,
		UUID correlationId,
		CaseActivityVisibility visibility,
		boolean visibleToCaseTeam,
		Instant createdAt) {
}
