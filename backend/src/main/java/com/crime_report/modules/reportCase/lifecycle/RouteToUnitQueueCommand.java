package com.crime_report.modules.reportCase.lifecycle;

import java.util.UUID;

public record RouteToUnitQueueCommand(
		UUID caseId,
		UUID targetUnitId,
		QueueReason queueReason,
		InternalCaseStatus postRouteStatus) {
}
