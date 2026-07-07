package com.crime_report.modules.dispatch.docentities.repository;

/**
 * Open-case load predicates aligned with {@link DispatchQueryRepository}.
 */
final class DutyShiftOpenCaseLoadSql {

	private static final String WARD_DUTY_OFFICER_LOAD = """
		    WHERE EXISTS (
		              SELECT 1
		              FROM case_assignments ca
		              WHERE ca.case_id = rc.id
		                AND ca.user_id = ds.user_id
		                AND ca.assignment_role = 'PRIMARY'
		                AND ca.removed_at IS NULL
		          )
		      AND rc.province_code = ds.province_code
		      AND rc.ward_code = ds.ward_code
		      AND rc.status IN ('NEW', 'VERIFYING')
		      AND rc.deleted_at IS NULL
		""";

	private static final String PROVINCE_DUTY_OFFICER_LOAD = """
		    WHERE EXISTS (
		              SELECT 1
		              FROM case_assignments ca
		              WHERE ca.case_id = rc.id
		                AND ca.user_id = ds.user_id
		                AND ca.assignment_role = 'PRIMARY'
		                AND ca.removed_at IS NULL
		          )
		      AND rc.province_code = ds.province_code
		      AND rc.status IN ('NEW', 'VERIFYING')
		      AND rc.deleted_at IS NULL
		""";

	private static final String INVESTIGATOR_LOAD = """
		    WHERE EXISTS (
		              SELECT 1
		              FROM case_assignments ca
		              WHERE ca.case_id = rc.id
		                AND ca.user_id = ds.user_id
		                AND ca.assignment_role = 'PRIMARY'
		                AND ca.removed_at IS NULL
		          )
		      AND rc.handling_unit_id = ds.unit_id
		      AND rc.status = 'TRANSFERRED_TO_INVESTIGATION'
		      AND rc.deleted_at IS NULL
		""";

	static final String OPEN_CASE_COUNT_EXPRESSION = """
			CASE
			  WHEN ds.role_on_duty = 'INVESTIGATOR' THEN COALESCE((
			    SELECT COUNT(*)
			    FROM report_cases rc
			"""
			+ INVESTIGATOR_LOAD
			+ """
			  ), 0)
			  WHEN ds.ward_code IS NULL THEN COALESCE((
			    SELECT COUNT(*)
			    FROM report_cases rc
			"""
			+ PROVINCE_DUTY_OFFICER_LOAD
			+ """
			  ), 0)
			  ELSE COALESCE((
			    SELECT COUNT(*)
			    FROM report_cases rc
			"""
			+ WARD_DUTY_OFFICER_LOAD
			+ """
			  ), 0)
			END
			""";

	private DutyShiftOpenCaseLoadSql() {
	}
}
