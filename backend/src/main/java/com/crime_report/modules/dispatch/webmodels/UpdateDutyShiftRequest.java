package com.crime_report.modules.dispatch.webmodels;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record UpdateDutyShiftRequest(
		@NotNull Instant startsAt,
		@NotNull Instant endsAt) {
}
