package com.crime_report.modules.reportCase.lifecycle;

/** Sortable columns for the officer case list. */
public enum InternalReportCaseSortKey {
	CASE_CODE,
	URGENCY,
	STATUS,
	CATEGORY,
	REPORTED_AT,
	PRIMARY_OFFICER;

	public static InternalReportCaseSortKey fromParam(String value) {
		if (value == null || value.isBlank()) {
			return REPORTED_AT;
		}
		return switch (value) {
			case "caseCode" -> CASE_CODE;
			case "urgency" -> URGENCY;
			case "status" -> STATUS;
			case "category" -> CATEGORY;
			case "reportedAt" -> REPORTED_AT;
			case "primaryOfficer" -> PRIMARY_OFFICER;
			default -> null;
		};
	}
}
