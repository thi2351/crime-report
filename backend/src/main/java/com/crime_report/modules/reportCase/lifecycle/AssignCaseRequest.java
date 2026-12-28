package com.crime_report.modules.reportCase.lifecycle;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AssignCaseRequest(
		@NotNull UUID assignedOfficerId,
		int version) {
}
