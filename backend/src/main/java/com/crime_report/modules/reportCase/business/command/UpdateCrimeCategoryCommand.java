package com.crime_report.modules.reportCase.business.command;

import java.util.UUID;

public record UpdateCrimeCategoryCommand(
		UUID categoryId,
		String name,
		String description,
		String defaultUrgencyLevel,
		String defaultDepartmentType,
		Boolean active) {
}
