package com.crime_report.modules.reportCase.lifecycle;

public enum UnitQueuePhase {
	VERIFICATION,
	INVESTIGATION;

	public InternalCaseStatus queueStatus() {
		return switch (this) {
			case VERIFICATION -> InternalCaseStatus.NEW;
			case INVESTIGATION -> InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION;
		};
	}

	public String expectedDutyRole() {
		return switch (this) {
			case VERIFICATION -> "DUTY_OFFICER";
			case INVESTIGATION -> "INVESTIGATOR";
		};
	}
}
