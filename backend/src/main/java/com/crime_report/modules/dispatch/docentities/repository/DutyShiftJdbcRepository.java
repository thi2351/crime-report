package com.crime_report.modules.dispatch.docentities.repository;

import com.crime_report.modules.dispatch.domain.DutyShiftListFilter;
import com.crime_report.modules.dispatch.domain.DutyShiftRow;
import com.crime_report.shared.exception.DutyShiftErrors;
import com.crime_report.shared.exception.Errors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class DutyShiftJdbcRepository {

	private static final String SELECT_COLUMNS = """
			SELECT ds.id, ds.user_id, u.username AS officer_display_name, ds.unit_id,
			       ds.role_on_duty, ds.province_code, ds.ward_code, ds.starts_at, ds.ends_at,
			       %s AS open_case_count,
			       CASE WHEN ? >= ds.starts_at AND ? < ds.ends_at THEN TRUE ELSE FALSE END AS active_now
			FROM duty_shifts ds
			INNER JOIN users u ON u.id = ds.user_id
			""".formatted(DutyShiftOpenCaseLoadSql.OPEN_CASE_COUNT_EXPRESSION);

	private final JdbcTemplate jdbc;

	public DutyShiftJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public List<DutyShiftRow> list(DutyShiftListFilter filter) {
		StringBuilder sql = new StringBuilder(SELECT_COLUMNS);
		List<Object> params = new ArrayList<>();
		params.add(Timestamp.from(filter.at()));
		params.add(Timestamp.from(filter.at()));
		appendFilterClauses(sql, params, filter);
		sql.append(" ORDER BY ds.starts_at, u.username");
		return jdbc.query(sql.toString(), rowMapper(filter.at()), params.toArray());
	}

	public List<DutyShiftRow> listActiveAtUnit(UUID unitId, Instant at) {
		String sql = SELECT_COLUMNS
				+ """
				 WHERE ds.unit_id = ?
				   AND ds.starts_at <= ?
				   AND ? < ds.ends_at
				 ORDER BY ds.role_on_duty, u.username
				""";
		return jdbc.query(
				sql,
				rowMapper(at),
				Timestamp.from(at),
				Timestamp.from(at),
				unitId,
				Timestamp.from(at),
				Timestamp.from(at));
	}

	public Optional<DutyShiftRow> findById(UUID shiftId) {
		Instant at = Instant.now();
		String sql = SELECT_COLUMNS + " WHERE ds.id = ?";
		List<DutyShiftRow> rows = jdbc.query(
				sql,
				rowMapper(at),
				Timestamp.from(at),
				Timestamp.from(at),
				shiftId);
		return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
	}

	public DutyShiftRow requireById(UUID shiftId) {
		return findById(shiftId).orElseThrow(() -> Errors.notFound(DutyShiftErrors.DUTY_SHIFT_NOT_FOUND));
	}

	public void insert(
			UUID id,
			UUID userId,
			UUID unitId,
			String roleOnDuty,
			String provinceCode,
			String wardCode,
			Instant startsAt,
			Instant endsAt,
			Instant createdAt) {
		jdbc.update(
				"""
				INSERT INTO duty_shifts (
				    id, user_id, unit_id, role_on_duty, province_code, ward_code,
				    starts_at, ends_at, created_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				id,
				userId,
				unitId,
				roleOnDuty,
				provinceCode,
				wardCode,
				Timestamp.from(startsAt),
				Timestamp.from(endsAt),
				Timestamp.from(createdAt));
	}

	public void updateTimes(UUID shiftId, Instant startsAt, Instant endsAt) {
		jdbc.update(
				"""
				UPDATE duty_shifts
				SET starts_at = ?, ends_at = ?
				WHERE id = ?
				""",
				Timestamp.from(startsAt),
				Timestamp.from(endsAt),
				shiftId);
	}

	public void deleteById(UUID shiftId) {
		jdbc.update("DELETE FROM duty_shifts WHERE id = ?", shiftId);
	}

	public boolean existsOverlap(UUID userId, UUID excludeShiftId, Instant startsAt, Instant endsAt) {
		String excludeClause = excludeShiftId == null ? "" : " AND id <> ? ";
		String sql = """
				SELECT COUNT(*) FROM duty_shifts
				WHERE user_id = ?
				"""
				+ excludeClause
				+ """
				  AND starts_at < ?
				  AND ends_at > ?
				""";
		Object[] params = excludeShiftId == null
				? new Object[] { userId, Timestamp.from(endsAt), Timestamp.from(startsAt) }
				: new Object[] { userId, excludeShiftId, Timestamp.from(endsAt), Timestamp.from(startsAt) };
		Long count = jdbc.queryForObject(sql, Long.class, params);
		return count != null && count > 0;
	}

	public boolean isOfficerInUnit(UUID userId, UUID unitId) {
		Long count = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM officer_jurisdictions
				WHERE user_id = ? AND unit_id = ?
				""",
				Long.class,
				userId,
				unitId);
		return count != null && count > 0;
	}

	public boolean isReferencedByAudit(UUID shiftId) {
		Long count = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_dispatch_audits WHERE duty_shift_id = ?",
				Long.class,
				shiftId);
		return count != null && count > 0;
	}

	private static void appendFilterClauses(StringBuilder sql, List<Object> params, DutyShiftListFilter filter) {
		sql.append(" WHERE 1=1");
		if (filter.unitId() != null) {
			sql.append(" AND ds.unit_id = ?");
			params.add(filter.unitId());
		}
		if (filter.userId() != null) {
			sql.append(" AND ds.user_id = ?");
			params.add(filter.userId());
		}
		if (Boolean.TRUE.equals(filter.activeOnly())) {
			sql.append(" AND ds.starts_at <= ? AND ? < ds.ends_at");
			params.add(Timestamp.from(filter.at()));
			params.add(Timestamp.from(filter.at()));
		}
		if (filter.from() != null) {
			sql.append(" AND ds.ends_at > ?");
			params.add(Timestamp.from(filter.from()));
		}
		if (filter.to() != null) {
			sql.append(" AND ds.starts_at < ?");
			params.add(Timestamp.from(filter.to()));
		}
	}

	private static RowMapper<DutyShiftRow> rowMapper(Instant at) {
		return (rs, rowNum) -> new DutyShiftRow(
				rs.getObject("id", UUID.class),
				rs.getObject("user_id", UUID.class),
				rs.getString("officer_display_name"),
				rs.getObject("unit_id", UUID.class),
				rs.getString("role_on_duty"),
				rs.getString("province_code"),
				rs.getString("ward_code"),
				toInstant(rs.getTimestamp("starts_at")),
				toInstant(rs.getTimestamp("ends_at")),
				rs.getInt("open_case_count"),
				rs.getBoolean("active_now"));
	}

	private static Instant toInstant(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}
}
