package com.crime_report.modules.auth.domain;

public enum RoleCode {
	CITIZEN,
	DUTY_OFFICER,
	INVESTIGATOR,
	DISPATCHER,
	COMMANDER,
	ADMIN;

	public String authority() {
		return "ROLE_" + name();
	}
}
