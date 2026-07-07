package com.crime_report.modules.reportCase.docEntities.repository;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class UnitNotificationJdbcRepository {

	private final JdbcTemplate jdbc;

	public UnitNotificationJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insertIfAbsent(
			UUID id,
			UUID unitId,
			UUID userId,
			UUID caseId,
			UUID sourceEventId,
			String notificationType,
			Instant createdAt) {
		if (usesH2()) {
			insertIfAbsentForH2(id, unitId, userId, caseId, sourceEventId, notificationType, createdAt);
			return;
		}
		jdbc.update(
				"""
				INSERT INTO unit_notifications (id, unit_id, user_id, case_id, source_event_id, notification_type, created_at)
				VALUES (?, ?, ?, ?, ?, ?, ?)
				ON CONFLICT (source_event_id, user_id) DO NOTHING
				""",
				id,
				unitId,
				userId,
				caseId,
				sourceEventId,
				notificationType,
				Timestamp.from(createdAt));
	}

	private void insertIfAbsentForH2(
			UUID id,
			UUID unitId,
			UUID userId,
			UUID caseId,
			UUID sourceEventId,
			String notificationType,
			Instant createdAt) {
		try {
			jdbc.update(
					"""
					INSERT INTO unit_notifications (id, unit_id, user_id, case_id, source_event_id, notification_type, created_at)
					VALUES (?, ?, ?, ?, ?, ?, ?)
					""",
					id,
					unitId,
					userId,
					caseId,
					sourceEventId,
					notificationType,
					Timestamp.from(createdAt));
		}
		catch (DuplicateKeyException ex) {
			if (!isSourceEventUserConflict(ex)) {
				throw ex;
			}
		}
	}

	private boolean isSourceEventUserConflict(DuplicateKeyException ex) {
		Throwable cause = ex;
		while (cause != null) {
			if (cause instanceof SQLException sqlEx && "23505".equals(sqlEx.getSQLState())) {
				return true;
			}
			cause = cause.getCause();
		}
		return false;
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
