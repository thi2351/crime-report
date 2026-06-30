package com.crime_report.modules.reportCase.business.command;

import java.util.UUID;

public record InitiateInvestigationHandoffCommand(
		UUID caseId,
		UUID targetUnitId,
		String reason,
		int version) {
}
