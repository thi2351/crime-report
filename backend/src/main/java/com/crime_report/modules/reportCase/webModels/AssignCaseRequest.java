package com.crime_report.modules.reportCase.webModels;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignCaseRequest(
		@NotNull UUID assignedOfficerId,
		int version,
		String lockToken) {
}
