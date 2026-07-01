package com.crime_report.modules.urgencyscoring.webModels;

import java.time.Instant;

public record UrgencyCriterionResponse(
		String code,
		String label,
		String questionText,
		int weight,
		int sortOrder,
		boolean active,
		Instant updatedAt) {
}
