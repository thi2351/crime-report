package com.crime_report.modules.reportCase.lifecycle;

/** Citizen-facing status — mapped from {@link InternalCaseStatus}, not stored in DB. */
public enum PublicCaseStatus {
	RECEIVED,
	UNDER_REVIEW,
	IN_PROGRESS,
	COMPLETED,
	REJECTED
}
