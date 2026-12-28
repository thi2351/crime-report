package com.crime_report.modules.reportCase.lifecycle;

/**
 * Shared SQL fragments for unit-queue predicates (unassigned cases at a handling unit).
 */
public final class UnitQueueSql {

	private UnitQueueSql() {
	}

	public static final String UNASSIGNED_AT_HANDLING_UNIT_LIST =
			"""
			 AND rc.handling_unit_id = ?
			 AND NOT EXISTS (
			     SELECT 1
			     FROM case_assignments ca
			     WHERE ca.case_id = rc.id
			       AND ca.assignment_role = 'PRIMARY'
			       AND ca.removed_at IS NULL
			 )
			""";

	public static final String UNASSIGNED_AT_HANDLING_UNIT_UPDATE =
			"""
			 AND handling_unit_id = ?
			 AND NOT EXISTS (
			     SELECT 1
			     FROM case_assignments ca
			     WHERE ca.case_id = report_cases.id
			       AND ca.assignment_role = 'PRIMARY'
			       AND ca.removed_at IS NULL
			 )
			""";
}
