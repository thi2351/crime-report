package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.modules.reportCase.domain.CaseNoteRow;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class CaseNoteJdbcRepository {

	private final JdbcTemplate jdbc;

	public CaseNoteJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insert(UUID id, UUID caseId, UUID createdBy, Instant createdAt) {
		jdbc.update(
				"""
				INSERT INTO case_notes (id, case_id, created_by, created_at)
				VALUES (?, ?, ?, ?)
				""",
				id,
				caseId,
				createdBy,
				Timestamp.from(createdAt));
	}

	public CaseNoteRow requireByIdAndCaseId(UUID noteId, UUID caseId) {
		return findByIdAndCaseId(noteId, caseId)
				.orElseThrow(() -> Errors.notFound(ReportCaseErrors.CASE_NOTE_NOT_FOUND));
	}

	public void lockForUpdate(UUID noteId, UUID caseId) {
		requireByIdAndCaseId(noteId, caseId);
		jdbc.queryForObject(
				"""
				SELECT id FROM case_notes
				WHERE id = ? AND case_id = ?
				FOR UPDATE
				""",
				UUID.class,
				noteId,
				caseId);
	}

	public Optional<CaseNoteRow> findByIdAndCaseId(UUID noteId, UUID caseId) {
		var rows = jdbc.query(
				"""
				SELECT id, case_id, created_by, created_at
				FROM case_notes
				WHERE id = ? AND case_id = ?
				""",
				(rs, rowNum) -> new CaseNoteRow(
						rs.getObject("id", UUID.class),
						rs.getObject("case_id", UUID.class),
						rs.getObject("created_by", UUID.class),
						rs.getTimestamp("created_at").toInstant()),
				noteId,
				caseId);
		return rows.stream().findFirst();
	}
}
