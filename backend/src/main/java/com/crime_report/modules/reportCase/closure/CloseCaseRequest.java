package com.crime_report.modules.reportCase.closure;

import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CloseCaseRequest(
		@NotNull InternalCaseStatus toStatus,
		int version,
		String description,
		UUID attachmentId,
		String lockToken) {
}
