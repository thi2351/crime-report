package com.crime_report.modules.urgencyscoring.webmodels;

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
