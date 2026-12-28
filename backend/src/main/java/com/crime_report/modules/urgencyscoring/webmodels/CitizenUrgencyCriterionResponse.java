package com.crime_report.modules.urgencyscoring.webmodels;

public record CitizenUrgencyCriterionResponse(
		String code,
		String questionText,
		int sortOrder) {
}
