package com.crime_report.modules.reportCase.webModels;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminCategoryResponse(
		UUID id,
		String code,
		String name,
		String description,
		String defaultUrgencyLevel,
		int baseUrgencyScore,
		String defaultDepartmentType,
		boolean active,
		List<String> enabledCriterionCodes,
		Instant createdAt,
		Instant updatedAt,
		Instant deletedAt) {
}
