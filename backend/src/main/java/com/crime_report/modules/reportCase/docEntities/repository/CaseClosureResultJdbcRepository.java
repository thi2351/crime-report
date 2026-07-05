package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.modules.reportCase.domain.CaseClosureResultRow;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class CaseClosureResultJdbcRepository {

	private final JdbcTemplate jdbc;

	public CaseClosureResultJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insert(
			UUID id,
			UUID caseId,
			int closureSequence,
			InternalCaseStatus closureType,
			String descriptionText,
			InternalCaseStatus statusAtClose,
			String fileName,
			String mimeType,
			Long fileSize,
			String storageBucket,
			String storageKey,
			UUID publishedBy,
			Instant publishedAt) {
		jdbc.update(
				"""
				INSERT INTO case_closure_results (
				    id, case_id, closure_sequence, closure_type, description_text, status_at_close,
				    file_name, mime_type, file_size, storage_bucket, storage_key,
				    published_by, published_at, superseded_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL)
				""",
				id,
				caseId,
				closureSequence,
				closureType.name(),
				descriptionText,
				statusAtClose.name(),
				fileName,
				mimeType,
				fileSize,
				storageBucket,
				storageKey,
				publishedBy,
				Timestamp.from(publishedAt));
	}

	public int findMaxSequence(UUID caseId) {
		Integer max = jdbc.queryForObject(
				"SELECT COALESCE(MAX(closure_sequence), 0) FROM case_closure_results WHERE case_id = ?",
				Integer.class,
				caseId);
		return max != null ? max : 0;
	}

	public Optional<CaseClosureResultRow> findActiveByCaseId(UUID caseId) {
		var rows = jdbc.query(
				"""
				SELECT id, case_id, closure_sequence, closure_type, description_text, status_at_close,
				       file_name, mime_type, file_size, storage_bucket, storage_key,
				       published_by, published_at, superseded_at
				FROM case_closure_results
				WHERE case_id = ? AND superseded_at IS NULL
				""",
				(rs, rowNum) -> mapRow(rs),
				caseId);
		return rows.stream().findFirst();
	}

	public CaseClosureResultRow requireActiveByCaseId(UUID caseId) {
		return findActiveByCaseId(caseId)
				.orElseThrow(() -> Errors.notFound(ReportCaseErrors.CLOSURE_RESULT_NOT_FOUND));
	}

	public void supersedeActive(UUID caseId, Instant supersededAt) {
		jdbc.update(
				"UPDATE case_closure_results SET superseded_at = ? WHERE case_id = ? AND superseded_at IS NULL",
				Timestamp.from(supersededAt),
				caseId);
	}

	public boolean hasActiveClosure(UUID caseId) {
		Integer count = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_closure_results WHERE case_id = ? AND superseded_at IS NULL",
				Integer.class,
				caseId);
		return count != null && count > 0;
	}

	private static CaseClosureResultRow mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
		Timestamp superseded = rs.getTimestamp("superseded_at");
		Long fileSize = rs.getObject("file_size") != null ? rs.getLong("file_size") : null;
		return new CaseClosureResultRow(
				rs.getObject("id", UUID.class),
				rs.getObject("case_id", UUID.class),
				rs.getInt("closure_sequence"),
				InternalCaseStatus.valueOf(rs.getString("closure_type")),
				rs.getString("description_text"),
				InternalCaseStatus.valueOf(rs.getString("status_at_close")),
				rs.getString("file_name"),
				rs.getString("mime_type"),
				fileSize,
				rs.getString("storage_bucket"),
				rs.getString("storage_key"),
				rs.getObject("published_by", UUID.class),
				rs.getTimestamp("published_at").toInstant(),
				superseded != null ? superseded.toInstant() : null);
	}
}
