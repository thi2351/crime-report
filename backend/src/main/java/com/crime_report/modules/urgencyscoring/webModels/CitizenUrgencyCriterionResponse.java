package com.crime_report.modules.urgencyscoring.webModels;

public record CitizenUrgencyCriterionResponse(
		String code,
		String questionText,
		int sortOrder) {
}
