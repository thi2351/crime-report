package com.crime_report.modules.reportCase.domain;

/**
 * Structured detail for an activity log entry — either a transfer/handoff (from → to)
 * or a subject-only action (evidence upload, description/location edit, …).
 */
public record CaseActivityEventDetail(
		CaseActivityDetailPattern pattern,
		String fromLabel,
		String toLabel,
		String targetOfficerUsername,
		CaseActivitySubjectType subjectType,
		String subjectLabel) {

	public static CaseActivityEventDetail none() {
		return new CaseActivityEventDetail(
				CaseActivityDetailPattern.NONE, null, null, null, null, null);
	}

	public static CaseActivityEventDetail transfer(
			String fromLabel, String toLabel, String targetOfficerUsername) {
		return new CaseActivityEventDetail(
				CaseActivityDetailPattern.TRANSFER,
				fromLabel,
				toLabel,
				targetOfficerUsername,
				null,
				null);
	}

	public static CaseActivityEventDetail subject(CaseActivitySubjectType subjectType, String subjectLabel) {
		return new CaseActivityEventDetail(
				CaseActivityDetailPattern.SUBJECT,
				null,
				null,
				null,
				subjectType,
				subjectLabel);
	}

	public boolean hasContent() {
		return pattern != CaseActivityDetailPattern.NONE;
	}
}
