package com.crime_report.modules.reportCase.activity;

public enum CaseActivityEventType {
	CASE_SUBMITTED,
	CASE_QUEUED,
	CASE_CLAIMED,
	UNIT_TRANSFERRED,
	STATUS_CHANGED,
	CASE_OPENED,
	OFFICER_ASSIGNED,
	ROUTING_REQUESTED,
	ROUTING_ACCEPTED,
	ROUTING_REJECTED,
	INVESTIGATION_HANDOFF,
	EVIDENCE_ADDED,
	STAFF_ADDED,
	STAFF_REMOVED,
	PRIMARY_REASSIGNED,
	CASE_FIELD_UPDATED,
	NOTE_CREATED,
	NOTE_UPDATED,
	CASE_CLOSED;

	/** Maps legacy {@code EVIDENCE_UPLOADED} rows to the canonical evidence-append type. */
	public static CaseActivityEventType fromStored(String raw) {
		if ("EVIDENCE_UPLOADED".equals(raw)) {
			return EVIDENCE_ADDED;
		}
		return valueOf(raw);
	}
}
