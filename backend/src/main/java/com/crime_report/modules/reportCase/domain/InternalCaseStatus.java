package com.crime_report.modules.reportCase.domain;

/** Internal statuses stored in DB — never expose directly to citizens. */
public enum InternalCaseStatus {
	NEW,
	VERIFYING,
	TRANSFERRED_TO_INVESTIGATION,
	RESOLVED,
	SPAM;

	public boolean isClosedForEvidenceUpload() {
		return this == RESOLVED || this == SPAM;
	}
}
