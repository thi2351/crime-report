package com.crime_report.testsupport;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Deletes report cases and the child rows that Postgres foreign keys refuse to leave behind.
 */
public final class TestCaseCleanup {

	private TestCaseCleanup() {
	}

	public static void deleteCasesWhere(JdbcTemplate jdbc, String caseWhereSql, Object... args) {
		String caseIds = "SELECT id FROM report_cases WHERE " + caseWhereSql;
		jdbc.update(
				"DELETE FROM case_note_versions WHERE note_id IN (SELECT id FROM case_notes WHERE case_id IN ("
						+ caseIds + "))",
				args);
		jdbc.update("DELETE FROM case_notes WHERE case_id IN (" + caseIds + ")", args);
		jdbc.update("DELETE FROM case_closure_attachments WHERE case_id IN (" + caseIds + ")", args);
		jdbc.update("DELETE FROM case_closure_results WHERE case_id IN (" + caseIds + ")", args);
		jdbc.update("DELETE FROM evidence_files WHERE case_id IN (" + caseIds + ")", args);
		jdbc.update("DELETE FROM reporter_identity_access_log WHERE case_id IN (" + caseIds + ")", args);
		jdbc.update("DELETE FROM case_routing_requests WHERE case_id IN (" + caseIds + ")", args);
		jdbc.update("DELETE FROM case_dispatch_audits WHERE case_id IN (" + caseIds + ")", args);
		jdbc.update("DELETE FROM case_events WHERE case_id IN (" + caseIds + ")", args);
		jdbc.update("DELETE FROM case_assignments WHERE case_id IN (" + caseIds + ")", args);
		jdbc.update("DELETE FROM citizen_case_links WHERE case_id IN (" + caseIds + ")", args);
		jdbc.update("DELETE FROM report_cases WHERE " + caseWhereSql, args);
	}

	public static void deleteGeneratedCases(JdbcTemplate jdbc) {
		deleteCasesWhere(jdbc, "case_code LIKE 'RC-%' OR case_code LIKE 'CASE-%'");
	}
}
