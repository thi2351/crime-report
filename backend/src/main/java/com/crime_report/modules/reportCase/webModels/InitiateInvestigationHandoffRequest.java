package com.crime_report.modules.reportCase.webModels;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record InitiateInvestigationHandoffRequest(
		@NotNull UUID targetUnitId,
		@NotBlank String reason,
		@Positive int version) {
}
