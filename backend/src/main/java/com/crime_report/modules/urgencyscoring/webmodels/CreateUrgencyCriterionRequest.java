package com.crime_report.modules.urgencyscoring.webmodels;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUrgencyCriterionRequest(
		@NotBlank @Size(max = 50) @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]*$") String code,
		@NotBlank @Size(max = 255) String label,
		@NotBlank @Size(max = 500) String questionText,
		@NotNull @Min(0) @Max(100) Integer weight,
		@NotNull @Min(0) Integer sortOrder,
		Boolean active) {
}
