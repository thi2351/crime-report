package com.crime_report.modules.urgencyscoring.domain;

import java.time.Instant;

public record UrgencyCriterion(
		String code,
		String label,
		String questionText,
		int weight,
		int sortOrder,
		boolean active,
		Instant updatedAt) {
}
