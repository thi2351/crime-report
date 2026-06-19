package com.crime_report.modules.reportCase.docEntities.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.UUID;

@Repository
public class CitizenCaseLinkJdbcRepository {

	private final JdbcTemplate jdbc;

	public CitizenCaseLinkJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insert(String subjectLookupKey, UUID caseId, Instant createdAt) {
		jdbc.update(
				"""
				INSERT INTO citizen_case_links (id, subject_lookup_key, case_id, created_at)
				VALUES (?, ?, ?, ?)
				""",
				UUID.randomUUID(),
				subjectLookupKey,
				caseId,
				java.sql.Timestamp.from(createdAt));
	}

	public boolean existsByCaseIdAndLookupKey(UUID caseId, String subjectLookupKey) {
		Integer count = jdbc.queryForObject(
				"""
				SELECT COUNT(*)
				FROM citizen_case_links
				WHERE case_id = ? AND subject_lookup_key = ?
				""",
				Integer.class,
				caseId,
				subjectLookupKey);
		return count != null && count > 0;
	}
}
