package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.modules.reportCase.domain.ClosureAttachmentRow;
import com.crime_report.modules.reportCase.domain.ClosureAttachmentUploadStatus;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ClosureAttachmentJdbcRepository {

	private final JdbcTemplate jdbc;

	public ClosureAttachmentJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insert(
			UUID id,
			UUID caseId,
			UUID uploadedBy,
			String fileName,
			String mimeType,
			long fileSize,
			String storageBucket,
			String storageKey,
			ClosureAttachmentUploadStatus uploadStatus,
			Instant uploadExpiresAt,
			Instant createdAt) {
		jdbc.update(
				"""
				INSERT INTO case_closure_attachments (
				    id, case_id, uploaded_by, file_name, mime_type, file_size,
				    storage_bucket, storage_key, upload_status, upload_expires_at,
				    created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				id,
				caseId,
				uploadedBy,
				fileName,
				mimeType,
				fileSize,
				storageBucket,
				storageKey,
				uploadStatus.name(),
				uploadExpiresAt != null ? Timestamp.from(uploadExpiresAt) : null,
				Timestamp.from(createdAt),
				Timestamp.from(createdAt));
	}

	public ClosureAttachmentRow requireById(UUID id) {
		return findById(id).orElseThrow(() -> Errors.notFound(ReportCaseErrors.CLOSURE_ATTACHMENT_NOT_FOUND));
	}

	public Optional<ClosureAttachmentRow> findById(UUID id) {
		var rows = jdbc.query(
				"""
				SELECT id, case_id, uploaded_by, file_name, mime_type, file_size,
				       storage_bucket, storage_key, upload_status, upload_expires_at,
				       created_at, updated_at
				FROM case_closure_attachments
				WHERE id = ?
				""",
				(rs, rowNum) -> mapRow(rs),
				id);
		return rows.stream().findFirst();
	}

	public void markUploaded(UUID id, Instant updatedAt) {
		jdbc.update(
				"UPDATE case_closure_attachments SET upload_status = ?, updated_at = ? WHERE id = ?",
				ClosureAttachmentUploadStatus.Uploaded.name(),
				Timestamp.from(updatedAt),
				id);
	}

	public void markLinked(UUID id, Instant updatedAt) {
		jdbc.update(
				"UPDATE case_closure_attachments SET upload_status = ?, updated_at = ? WHERE id = ?",
				ClosureAttachmentUploadStatus.Linked.name(),
				Timestamp.from(updatedAt),
				id);
	}

	private static ClosureAttachmentRow mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
		Timestamp expires = rs.getTimestamp("upload_expires_at");
		return new ClosureAttachmentRow(
				rs.getObject("id", UUID.class),
				rs.getObject("case_id", UUID.class),
				rs.getObject("uploaded_by", UUID.class),
				rs.getString("file_name"),
				rs.getString("mime_type"),
				rs.getLong("file_size"),
				rs.getString("storage_bucket"),
				rs.getString("storage_key"),
				ClosureAttachmentUploadStatus.valueOf(rs.getString("upload_status")),
				expires != null ? expires.toInstant() : null,
				rs.getTimestamp("created_at").toInstant(),
				rs.getTimestamp("updated_at").toInstant());
	}
}
