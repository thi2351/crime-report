package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.modules.reportCase.domain.CaseStatusHistoryRow;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public class CaseStatusHistoryJdbcRepository {

	private static final RowMapper<CaseStatusHistoryRow> ROW_MAPPER = (rs, rowNum) -> new CaseStatusHistoryRow(
			rs.getObject("id", UUID.class),
			rs.getObject("case_id", UUID.class),
			rs.getString("from_status"),
			rs.getString("to_status"),
			rs.getString("reason"),
			toInstant(rs.getTimestamp("changed_at")));

	private final JdbcTemplate jdbc;

	public CaseStatusHistoryJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insert(
			UUID id,
			UUID caseId,
			String fromStatus,
			String toStatus,
			String reason,
			UUID changedBy,
			Instant changedAt) {
		jdbc.update(
				"""
				INSERT INTO case_status_histories (
				    id, case_id, from_status, to_status, reason, changed_by, changed_at
				) VALUES (?, ?, ?, ?, ?, ?, ?)
				""",
				id,
				caseId,
				fromStatus,
				toStatus,
				reason,
				changedBy,
				Timestamp.from(changedAt));
	}

	public List<CaseStatusHistoryRow> findByCaseIdOrderByChangedAtAsc(UUID caseId) {
		return jdbc.query(
				"""
				SELECT id, case_id, from_status, to_status, reason, changed_at
				FROM case_status_histories
				WHERE case_id = ?
				ORDER BY changed_at ASC
				""",
				ROW_MAPPER,
				caseId);
	}

	private static Instant toInstant(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}
}
