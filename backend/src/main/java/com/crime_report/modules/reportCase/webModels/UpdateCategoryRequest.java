package com.crime_report.modules.reportCase.webModels;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.util.List;

public record UpdateCategoryRequest(
		String name,
		String description,
		String defaultUrgencyLevel,
		@Min(0) @Max(100) Integer baseUrgencyScore,
		String defaultDepartmentType,
		Boolean active,
		List<String> enabledCriterionCodes) {
}
