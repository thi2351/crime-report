package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.shared.exception.RoutingErrors;

import com.crime_report.modules.reportCase.domain.CaseRoutingRequestRow;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.RoutingRequestStatus;
import com.crime_report.modules.reportCase.domain.RoutingType;
import com.crime_report.shared.exception.Errors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class CaseRoutingRequestJdbcRepository {

	private static final String SELECT_COLUMNS = """
			SELECT crr.id, crr.case_id, crr.routing_type, crr.status,
			       crr.from_unit_id, crr.to_unit_id, tu.province_code AS to_unit_province_code,
			       crr.initiated_by_user_id, crr.reason, crr.case_status_before,
			       crr.resolved_by_user_id,
			       crr.resolved_at, crr.created_at, rc.case_code,
			       fu.name AS from_unit_name, tu.name AS to_unit_name
			FROM case_routing_requests crr
			INNER JOIN report_cases rc ON rc.id = crr.case_id
			INNER JOIN police_units fu ON fu.id = crr.from_unit_id
			INNER JOIN police_units tu ON tu.id = crr.to_unit_id
			""";

	private static final RowMapper<CaseRoutingRequestRow> ROW_MAPPER = (rs, rowNum) ->
			new CaseRoutingRequestRow(
					rs.getObject("id", UUID.class),
					rs.getObject("case_id", UUID.class),
					RoutingType.valueOf(rs.getString("routing_type")),
					RoutingRequestStatus.valueOf(rs.getString("status")),
					rs.getObject("from_unit_id", UUID.class),
					rs.getObject("to_unit_id", UUID.class),
					rs.getString("to_unit_province_code"),
					rs.getObject("initiated_by_user_id", UUID.class),
					rs.getString("reason"),
					InternalCaseStatus.valueOf(rs.getString("case_status_before")),
					rs.getObject("resolved_by_user_id", UUID.class),
					toInstant(rs.getTimestamp("resolved_at")),
					toInstant(rs.getTimestamp("created_at")),
					rs.getString("case_code"),
					rs.getString("from_unit_name"),
					rs.getString("to_unit_name"));

	private final JdbcTemplate jdbc;

	public CaseRoutingRequestJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insert(
			UUID id,
			UUID caseId,
			RoutingType routingType,
			UUID fromUnitId,
			UUID toUnitId,
			UUID initiatedByUserId,
			String reason,
			InternalCaseStatus caseStatusBefore,
			Instant createdAt) {
		jdbc.update(
				"""
				INSERT INTO case_routing_requests (
				    id, case_id, routing_type, status,
				    from_unit_id, to_unit_id,
				    initiated_by_user_id, reason, case_status_before, created_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				id,
				caseId,
				routingType.name(),
				RoutingRequestStatus.PENDING.name(),
				fromUnitId,
				toUnitId,
				initiatedByUserId,
				reason,
				caseStatusBefore.name(),
				Timestamp.from(createdAt));
	}

	public Optional<CaseRoutingRequestRow> findPendingByCaseId(UUID caseId) {
		var rows = jdbc.query(
				SELECT_COLUMNS + " WHERE crr.case_id = ? AND crr.status = ?",
				ROW_MAPPER,
				caseId,
				RoutingRequestStatus.PENDING.name());
		return rows.stream().findFirst().map(CaseRoutingRequestRow::withoutDisplayFields);
	}

	public boolean existsPendingByCaseId(UUID caseId) {
		Long count = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM case_routing_requests
				WHERE case_id = ? AND status = ?
				""",
				Long.class,
				caseId,
				RoutingRequestStatus.PENDING.name());
		return count != null && count > 0;
	}

	public CaseRoutingRequestRow requireById(UUID id) {
		return findById(id).orElseThrow(() -> Errors.notFound(RoutingErrors.ROUTING_REQUEST_NOT_FOUND));
	}

	public Optional<CaseRoutingRequestRow> findById(UUID id) {
		var rows = jdbc.query(SELECT_COLUMNS + " WHERE crr.id = ?", ROW_MAPPER, id);
		return rows.stream().findFirst();
	}

	public void resolve(
			UUID id,
			RoutingRequestStatus status,
			UUID resolvedByUserId,
			Instant resolvedAt,
			String resolvedReason) {
		int updated = jdbc.update(
				"""
				UPDATE case_routing_requests
				SET status = ?, resolved_by_user_id = ?, resolved_at = ?, resolved_reason = ?
				WHERE id = ? AND status = ?
				""",
				status.name(),
				resolvedByUserId,
				Timestamp.from(resolvedAt),
				resolvedReason,
				id,
				RoutingRequestStatus.PENDING.name());
		if (updated == 0) {
			throw Errors.badRequest(RoutingErrors.ROUTING_REQUEST_NOT_PENDING);
		}
	}

	public List<CaseRoutingRequestRow> listAllPending() {
		return jdbc.query(
				SELECT_COLUMNS + " WHERE crr.status = ? ORDER BY crr.created_at DESC",
				ROW_MAPPER,
				RoutingRequestStatus.PENDING.name());
	}

	public List<CaseRoutingRequestRow> listPendingForTargetUnits(List<UUID> unitIds) {
		if (unitIds.isEmpty()) {
			return List.of();
		}
		String placeholders = String.join(", ", unitIds.stream().map(u -> "?").toList());
		List<Object> params = new java.util.ArrayList<>();
		params.add(RoutingRequestStatus.PENDING.name());
		params.addAll(unitIds);
		return jdbc.query(
				SELECT_COLUMNS
						+ " WHERE crr.status = ? AND crr.to_unit_id IN ("
						+ placeholders
						+ ") ORDER BY crr.created_at DESC",
				ROW_MAPPER,
				params.toArray());
	}

	public List<CaseRoutingRequestRow> listPendingEscalationsForProvinces(List<String> provinceCodes) {
		if (provinceCodes.isEmpty()) {
			return List.of();
		}
		String placeholders = String.join(", ", provinceCodes.stream().map(p -> "?").toList());
		List<Object> params = new java.util.ArrayList<>();
		params.add(RoutingRequestStatus.PENDING.name());
		params.add(RoutingType.ESCALATE.name());
		params.addAll(provinceCodes);
		return jdbc.query(
				SELECT_COLUMNS
						+ """
				 INNER JOIN police_units tu2 ON tu2.id = crr.to_unit_id
				 WHERE crr.status = ?
				   AND crr.routing_type = ?
				   AND tu2.ward_code IS NULL
				   AND tu2.province_code::varchar IN ("""
						+ placeholders
						+ ") ORDER BY crr.created_at DESC",
				ROW_MAPPER,
				params.toArray());
	}

	private static Instant toInstant(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}
}
