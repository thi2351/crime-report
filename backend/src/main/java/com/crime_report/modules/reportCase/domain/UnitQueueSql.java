package com.crime_report.modules.reportCase.domain;

/**
 * Shared SQL fragments for unit-queue predicates (unassigned cases at a handling unit).
 */
public final class UnitQueueSql {

	private UnitQueueSql() {
	}

	public static final String UNASSIGNED_AT_HANDLING_UNIT_LIST =
			" AND rc.primary_officer_id IS NULL AND rc.handling_unit_id = ?";

	public static final String UNASSIGNED_AT_HANDLING_UNIT_UPDATE =
			" AND primary_officer_id IS NULL AND handling_unit_id = ?";
}
