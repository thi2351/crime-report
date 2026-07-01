package com.crime_report.modules.reportCase.business.command;

import java.util.List;
import java.util.UUID;

public record UpdateCrimeCategoryCommand(
		UUID categoryId,
		String name,
		String description,
		String defaultUrgencyLevel,
		Integer baseUrgencyScore,
		String defaultDepartmentType,
		Boolean active,
		List<String> enabledCriterionCodes) {
}
