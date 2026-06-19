package com.crime_report.modules.reportCase.business.command;

public record CreateCrimeCategoryCommand(
		String code,
		String name,
		String description,
		String defaultUrgencyLevel,
		String defaultDepartmentType,
		boolean active) {
}
