package com.crime_report.modules.reportCase.lifecycle;

/** Internal statuses stored in DB — never expose directly to citizens. */
public enum InternalCaseStatus {
	NEW,
	VERIFYING,
	/** Officer-initiated unit transfer/escalate awaiting target acceptance (story 10.12). */
	WAITING_FOR_TRANSFER,
	TRANSFERRED_TO_INVESTIGATION,
	RESOLVED,
	SPAM;

	public boolean isClosedForEvidenceUpload() {
		return this == RESOLVED || this == SPAM;
	}
}
