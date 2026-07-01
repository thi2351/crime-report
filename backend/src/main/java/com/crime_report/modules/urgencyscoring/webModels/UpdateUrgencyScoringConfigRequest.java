package com.crime_report.modules.urgencyscoring.webModels;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateUrgencyScoringConfigRequest(
		@NotNull @Min(0) @Max(100) Integer thresholdCritical,
		@NotNull @Min(0) @Max(100) Integer thresholdHigh,
		@NotNull @Min(0) @Max(100) Integer thresholdMedium) {
}
