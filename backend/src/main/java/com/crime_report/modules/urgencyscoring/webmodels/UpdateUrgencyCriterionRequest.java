package com.crime_report.modules.urgencyscoring.webmodels;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record UpdateUrgencyCriterionRequest(
		@Size(max = 255) String label,
		@Size(max = 500) String questionText,
		@Min(0) @Max(100) Integer weight,
		@Min(0) Integer sortOrder,
		Boolean active) {
}
