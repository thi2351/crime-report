package com.crime_report.modules.reportCase.docEntities.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
		return existsByCaseIdAndAnyLookupKey(caseId, List.of(subjectLookupKey));
	}

	public boolean existsByCaseIdAndAnyLookupKey(UUID caseId, List<String> subjectLookupKeys) {
		if (subjectLookupKeys == null || subjectLookupKeys.isEmpty()) {
			return false;
		}
		String placeholders = String.join(", ", Collections.nCopies(subjectLookupKeys.size(), "?"));
		List<Object> params = new ArrayList<>();
		params.add(caseId);
		params.addAll(subjectLookupKeys);
		Integer count = jdbc.queryForObject(
				"""
				SELECT COUNT(*)
				FROM citizen_case_links
				WHERE case_id = ? AND subject_lookup_key IN (%s)
				""".formatted(placeholders),
				Integer.class,
				params.toArray());
		return count != null && count > 0;
	}
}
