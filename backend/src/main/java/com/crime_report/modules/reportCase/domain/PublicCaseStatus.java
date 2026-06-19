package com.crime_report.modules.reportCase.domain;

/** Citizen-facing status — mapped from {@link InternalCaseStatus}, not stored in DB. */
public enum PublicCaseStatus {
	RECEIVED,
	UNDER_REVIEW,
	IN_PROGRESS,
	COMPLETED,
	REJECTED
}
