package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.modules.reportCase.domain.CaseNoteVersionRow;
import com.crime_report.modules.reportCase.domain.CaseNoteWithCurrentVersionRow;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class CaseNoteVersionJdbcRepository {

	private final JdbcTemplate jdbc;

	public CaseNoteVersionJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insert(UUID id, UUID noteId, int version, String bodyHtml, UUID editedBy, Instant editedAt) {
		jdbc.update(
				"""
				INSERT INTO case_note_versions (id, note_id, version, body_html, edited_by, edited_at)
				VALUES (?, ?, ?, ?, ?, ?)
				""",
				id,
				noteId,
				version,
				bodyHtml,
				editedBy,
				Timestamp.from(editedAt));
	}

	public int findMaxVersion(UUID noteId) {
		Integer max = jdbc.queryForObject(
				"SELECT COALESCE(MAX(version), 0) FROM case_note_versions WHERE note_id = ?",
				Integer.class,
				noteId);
		return max != null ? max : 0;
	}

	public Optional<CaseNoteVersionRow> findByNoteIdAndVersion(UUID noteId, int version) {
		var rows = jdbc.query(
				"""
				SELECT id, note_id, version, body_html, edited_by, edited_at
				FROM case_note_versions
				WHERE note_id = ? AND version = ?
				""",
				(rs, rowNum) -> mapVersionRow(rs),
				noteId,
				version);
		return rows.stream().findFirst();
	}

	public List<CaseNoteVersionRow> listByNoteId(UUID noteId) {
		return jdbc.query(
				"""
				SELECT id, note_id, version, body_html, edited_by, edited_at
				FROM case_note_versions
				WHERE note_id = ?
				ORDER BY version ASC
				""",
				(rs, rowNum) -> mapVersionRow(rs),
				noteId);
	}

	public List<CaseNoteWithCurrentVersionRow> listCurrentByCaseId(UUID caseId) {
		return jdbc.query(
				"""
				SELECT
				    n.id AS note_id,
				    n.case_id,
				    n.created_by,
				    n.created_at,
				    v.version AS current_version,
				    v.body_html,
				    v.edited_by,
				    u.username AS edited_by_username,
				    v.edited_at
				FROM case_notes n
				INNER JOIN case_note_versions v ON v.note_id = n.id
				INNER JOIN users u ON u.id = v.edited_by
				WHERE n.case_id = ?
				  AND v.version = (
				      SELECT MAX(v2.version) FROM case_note_versions v2 WHERE v2.note_id = n.id
				  )
				ORDER BY n.created_at ASC
				""",
				(rs, rowNum) -> new CaseNoteWithCurrentVersionRow(
						rs.getObject("note_id", UUID.class),
						rs.getObject("case_id", UUID.class),
						rs.getObject("created_by", UUID.class),
						rs.getTimestamp("created_at").toInstant(),
						rs.getInt("current_version"),
						rs.getString("body_html"),
						rs.getObject("edited_by", UUID.class),
						rs.getString("edited_by_username"),
						rs.getTimestamp("edited_at").toInstant()),
				caseId);
	}

	public List<CaseNoteVersionRow> listByNoteIdWithUsernames(UUID noteId) {
		return listByNoteId(noteId);
	}

	public List<CaseNoteVersionDetailRow> listVersionDetailsByNoteId(UUID noteId) {
		return jdbc.query(
				"""
				SELECT v.version, v.body_html, v.edited_by, u.username AS edited_by_username, v.edited_at
				FROM case_note_versions v
				INNER JOIN users u ON u.id = v.edited_by
				WHERE v.note_id = ?
				ORDER BY v.version ASC
				""",
				(rs, rowNum) -> new CaseNoteVersionDetailRow(
						rs.getInt("version"),
						rs.getString("body_html"),
						rs.getObject("edited_by", UUID.class),
						rs.getString("edited_by_username"),
						rs.getTimestamp("edited_at").toInstant()),
				noteId);
	}

	private static CaseNoteVersionRow mapVersionRow(java.sql.ResultSet rs) throws java.sql.SQLException {
		return new CaseNoteVersionRow(
				rs.getObject("id", UUID.class),
				rs.getObject("note_id", UUID.class),
				rs.getInt("version"),
				rs.getString("body_html"),
				rs.getObject("edited_by", UUID.class),
				rs.getTimestamp("edited_at").toInstant());
	}

	public record CaseNoteVersionDetailRow(
			int version,
			String bodyHtml,
			UUID editedBy,
			String editedByUsername,
			Instant editedAt) {
	}
}
