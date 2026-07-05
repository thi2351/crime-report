package com.crime_report.modules.reportCase.webModels;

import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CloseCaseRequest(
		@NotNull InternalCaseStatus toStatus,
		int version,
		String description,
		UUID attachmentId,
		String lockToken) {
}
