package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import java.util.UUID;

public record ChangeCaseStatusRequest(
		InternalCaseStatus toStatus,
		String reason,
		int version,
		String lockToken,
		UUID handlingUnitId) {
}
