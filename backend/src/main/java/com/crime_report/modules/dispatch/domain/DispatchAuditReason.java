package com.crime_report.modules.dispatch.domain;

public enum DispatchAuditReason {
	LOAD_BALANCED,
	NO_WARD_ON_DUTY,
	PROVINCE_ESCALATION_LOAD_BALANCED,
	NO_PROVINCE_ON_DUTY,
	UNIT_AUTO_STAFFED,
	NO_ON_DUTY_INVESTIGATOR
}
