package com.crime_report.modules.reportCase.webModels;

import jakarta.validation.constraints.NotBlank;

public record CreateCategoryRequest(
		@NotBlank String code,
		@NotBlank String name,
		String description,
		@NotBlank String defaultUrgencyLevel,
		@NotBlank String defaultDepartmentType,
		Boolean active) {
}
