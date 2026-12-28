package com.crime_report.modules.location.webmodels;

public record WardItem(
		int id,
		String name,
		String code,
		String slug,
		String type) {
}
