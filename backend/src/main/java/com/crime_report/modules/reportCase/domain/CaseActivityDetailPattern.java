package com.crime_report.modules.reportCase.domain;

public enum CaseActivityDetailPattern {
	/** Actor moved/handled case between units or officers (from → to). */
	TRANSFER,
	/** Actor changed a case field or uploaded content (subject only, no from→to). */
	SUBJECT,
	/** Status-only or other events with no structured detail line. */
	NONE
}
