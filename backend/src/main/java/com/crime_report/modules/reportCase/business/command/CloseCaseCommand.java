package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.reportCase.domain.InternalCaseStatus;

import java.util.UUID;

public record CloseCaseCommand(
		UUID caseId,
		InternalCaseStatus toStatus,
		int version,
		String description,
		UUID attachmentId,
		String lockToken) {
}
