package com.crime_report.modules.reportCase.business.command;

import java.util.List;

public record CreateCrimeCategoryCommand(
		String code,
		String name,
		String description,
		String defaultUrgencyLevel,
		Integer baseUrgencyScore,
		String defaultDepartmentType,
		boolean active,
		List<String> enabledCriterionCodes) {
}
