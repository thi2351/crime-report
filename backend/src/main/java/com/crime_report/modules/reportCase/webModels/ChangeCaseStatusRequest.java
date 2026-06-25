package com.crime_report.modules.reportCase.webModels;

import com.crime_report.modules.reportCase.domain.InternalCaseStatus;

import java.util.UUID;

public record ChangeCaseStatusRequest(
		InternalCaseStatus toStatus,
		String reason,
		int version,
		String lockToken,
		UUID assignedUnitId) {
}
