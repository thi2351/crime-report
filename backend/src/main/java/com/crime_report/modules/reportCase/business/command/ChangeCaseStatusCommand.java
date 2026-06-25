package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.reportCase.domain.InternalCaseStatus;

import java.util.UUID;

public record ChangeCaseStatusCommand(
		UUID caseId,
		InternalCaseStatus toStatus,
		String reason,
		int version,
		String lockToken,
		UUID assignedUnitId) {
}
