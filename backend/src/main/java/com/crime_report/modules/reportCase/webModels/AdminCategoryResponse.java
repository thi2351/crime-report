package com.crime_report.modules.reportCase.webModels;

import java.time.Instant;
import java.util.UUID;

public record AdminCategoryResponse(
		UUID id,
		String code,
		String name,
		String description,
		String defaultUrgencyLevel,
		String defaultDepartmentType,
		boolean active,
		Instant createdAt,
		Instant updatedAt,
		Instant deletedAt) {
}
