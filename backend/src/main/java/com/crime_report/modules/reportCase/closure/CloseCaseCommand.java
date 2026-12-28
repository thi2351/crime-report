package com.crime_report.modules.reportCase.closure;

import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import java.util.UUID;

public record CloseCaseCommand(
		UUID caseId,
		InternalCaseStatus toStatus,
		int version,
		String description,
		UUID attachmentId,
		String lockToken) {
}
