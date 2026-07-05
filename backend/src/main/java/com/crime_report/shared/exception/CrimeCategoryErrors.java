package com.crime_report.shared.exception;

public final class CrimeCategoryErrors {

	public static final ErrorItem CRIME_CATEGORY_DUPLICATE_CODE =
			new ErrorItem("code", "duplicate", "A category with this code already exists.");

	public static final ErrorItem CRIME_CATEGORY_NOT_FOUND =
			new ErrorItem("categoryId", "not_found", "Crime category not found.");

	private CrimeCategoryErrors() {
	}
}
