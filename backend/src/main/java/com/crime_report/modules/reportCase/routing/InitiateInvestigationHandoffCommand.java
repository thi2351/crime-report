package com.crime_report.modules.reportCase.routing;

import java.util.UUID;

public record InitiateInvestigationHandoffCommand(
		UUID caseId,
		UUID targetUnitId,
		String reason,
		int version) {
}
