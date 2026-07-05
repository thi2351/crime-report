package com.crime_report.modules.dispatch.webModels;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public record CreateDutyShiftRequest(
		@NotNull UUID userId,
		@NotBlank String roleOnDuty,
		@NotNull Instant startsAt,
		@NotNull Instant endsAt) {
}
