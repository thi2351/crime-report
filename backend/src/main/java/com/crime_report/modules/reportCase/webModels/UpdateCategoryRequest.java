package com.crime_report.modules.reportCase.webModels;

public record UpdateCategoryRequest(
		String name,
		String description,
		String defaultUrgencyLevel,
		String defaultDepartmentType,
		Boolean active) {
}
