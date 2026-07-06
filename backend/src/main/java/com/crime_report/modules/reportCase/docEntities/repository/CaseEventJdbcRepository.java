package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.modules.reportCase.domain.CaseActivityActorKind;
import com.crime_report.modules.reportCase.domain.CaseActivityEventType;
import com.crime_report.modules.reportCase.domain.CaseActivityVisibility;
import com.crime_report.modules.reportCase.domain.CaseEvent;
import com.crime_report.modules.reportCase.domain.CaseEventSeverity;
import com.crime_report.modules.reportCase.domain.CaseEventSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Repository
public class CaseEventJdbcRepository {

	private static final String INSERT = """
			INSERT INTO case_events (
			    id, case_id, event_type, actor_kind, actor_user_id, actor_unit_id, actor_role,
			    actor_label, source, severity, summary, payload, previous_state, new_state,
			    visibility, is_visible_to_case_team, created_at
			) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			""";

	private static final String INSERT_POSTGRES = """
			INSERT INTO case_events (
			    id, case_id, event_type, actor_kind, actor_user_id, actor_unit_id, actor_role,
			    actor_label, source, severity, summary, payload, previous_state, new_state,
			    visibility, is_visible_to_case_team, created_at
			) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), CAST(? AS jsonb), ?, ?, ?)
			""";

	private static final RowMapper<CaseEvent> ROW_MAPPER = (rs, rowNum) -> new CaseEvent(
			rs.getObject("id", UUID.class),
			rs.getObject("case_id", UUID.class),
			CaseActivityEventType.fromStored(rs.getString("event_type")),
			CaseActivityActorKind.valueOf(rs.getString("actor_kind")),
			rs.getObject("actor_user_id", UUID.class),
			rs.getObject("actor_unit_id", UUID.class),
			rs.getString("actor_role"),
			rs.getString("actor_label"),
			CaseEventSource.valueOf(rs.getString("source")),
			CaseEventSeverity.valueOf(rs.getString("severity")),
			rs.getString("summary"),
			rs.getString("payload"),
			rs.getString("previous_state"),
			rs.getString("new_state"),
			CaseActivityVisibility.valueOf(rs.getString("visibility")),
			rs.getBoolean("is_visible_to_case_team"),
			toInstant(rs.getTimestamp("created_at")));

	private final JdbcTemplate jdbc;

	public CaseEventJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insert(
			UUID id,
			UUID caseId,
			CaseActivityEventType eventType,
			CaseActivityActorKind actorKind,
			UUID actorUserId,
			UUID actorUnitId,
			String actorRole,
			String actorLabel,
			CaseEventSource source,
			CaseEventSeverity severity,
			String summary,
			String payloadJson,
			String previousStateJson,
			String newStateJson,
			CaseActivityVisibility visibility,
			boolean visibleToCaseTeam,
			Instant createdAt) {
		var sql = usesH2() ? INSERT : INSERT_POSTGRES;
		var payload = payloadJson != null ? payloadJson : "{}";
		jdbc.update(
				sql,
				id,
				caseId,
				eventType.name(),
				actorKind.name(),
				actorUserId,
				actorUnitId,
				actorRole,
				actorLabel,
				source.name(),
				severity.name(),
				summary,
				payload,
				previousStateJson,
				newStateJson,
				visibility.name(),
				visibleToCaseTeam,
				Timestamp.from(createdAt));
	}

	public List<CaseEvent> findByCaseIdOrderByCreatedAtAsc(UUID caseId) {
		return jdbc.query(
				"""
				SELECT id, case_id, event_type, actor_kind, actor_user_id, actor_unit_id, actor_role,
				       actor_label, source, severity, summary, payload, previous_state, new_state,
				       visibility, is_visible_to_case_team, created_at
				FROM case_events
				WHERE case_id = ?
				ORDER BY created_at ASC, id ASC
				""",
				ROW_MAPPER,
				caseId);
	}

	public List<CaseEvent> findUnpublished(int limit) {
		return jdbc.query(
				"""
				SELECT id, case_id, event_type, actor_kind, actor_user_id, actor_unit_id, actor_role,
				       actor_label, source, severity, summary, payload, previous_state, new_state,
				       visibility, is_visible_to_case_team, created_at
				FROM case_events
				WHERE published_at IS NULL
				ORDER BY created_at ASC, id ASC
				LIMIT ?
				""",
				ROW_MAPPER,
				limit);
	}

	public void markPublished(UUID id, Instant publishedAt) {
		jdbc.update(
				"UPDATE case_events SET published_at = ? WHERE id = ?",
				Timestamp.from(publishedAt),
				id);
	}

	private static Instant toInstant(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}

	private boolean usesH2() {
		try (var connection = Objects.requireNonNull(jdbc.getDataSource()).getConnection()) {
			return connection.getMetaData().getURL().contains(":h2:");
		}
		catch (SQLException ex) {
			throw new IllegalStateException("Failed to detect database type", ex);
		}
	}
}
