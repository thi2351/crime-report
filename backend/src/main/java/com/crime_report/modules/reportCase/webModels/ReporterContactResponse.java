package com.crime_report.modules.reportCase.webModels;

/** Current contact of the reporter, returned only by the audited decrypt endpoint (FR-19). */
public record ReporterContactResponse(
		String fullName,
		String phoneNumber,
		String email,
		String address) {
}
