package com.crime_report.modules.reportCase.webModels;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

public record CreateCategoryRequest(
		@NotBlank String code,
		@NotBlank String name,
		String description,
		@NotBlank String defaultUrgencyLevel,
		@Min(0) @Max(100) Integer baseUrgencyScore,
		@NotBlank String defaultDepartmentType,
		Boolean active,
		List<String> enabledCriterionCodes) {
}
