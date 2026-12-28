package com.crime_report.modules.dispatch.docentities.repository;

import com.crime_report.modules.dispatch.domain.ActiveDutyShift;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class DispatchQueryRepository {

	private static final String ACTIVE_SHIFT_WINDOW =
			"ds.starts_at <= CURRENT_TIMESTAMP AND CURRENT_TIMESTAMP < ds.ends_at";

	private final JdbcTemplate jdbc;

	public DispatchQueryRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public boolean hasOnDutyInvestigator(UUID unitId) {
		return Boolean.TRUE.equals(jdbc.queryForObject(
				"SELECT EXISTS (SELECT 1 FROM duty_shifts ds"
						+ " WHERE ds.unit_id = ? AND ds.role_on_duty = 'INVESTIGATOR' AND "
						+ ACTIVE_SHIFT_WINDOW + ")",
				Boolean.class,
				unitId));
	}

	public boolean isOnDutyRoleAtUnit(UUID userId, UUID unitId, String roleOnDuty) {
		return findActiveShiftForUser(userId, roleOnDuty)
				.map(shift -> unitId.equals(shift.unitId()))
				.orElse(false);
	}

	public Optional<ActiveDutyShift> findActiveShiftForUser(UUID userId) {
		return findActiveShiftForUser(userId, null);
	}

	public Optional<ActiveDutyShift> findActiveShiftForUser(UUID userId, String roleOnDuty) {
		String roleClause = roleOnDuty == null ? "" : " AND ds.role_on_duty = ? ";
		String sql = """
				SELECT ds.unit_id, pu.name AS unit_name, ds.ward_code, ds.ends_at, ds.role_on_duty
				FROM duty_shifts ds
				JOIN police_units pu ON pu.id = ds.unit_id
				WHERE ds.user_id = ?
				"""
				+ roleClause
				+ " AND "
				+ ACTIVE_SHIFT_WINDOW
				+ """
				 ORDER BY CASE pu.unit_type
				           WHEN 'INVESTIGATION_OFFICE' THEN 0
				           WHEN 'WARD' THEN 0
				           ELSE 1
				         END,
				         ds.ends_at DESC
				LIMIT 1
				""";
		Object[] params = roleOnDuty == null
				? new Object[] { userId }
				: new Object[] { userId, roleOnDuty };
		List<ActiveDutyShift> rows = jdbc.query(
				sql,
				(rs, rowNum) -> new ActiveDutyShift(
						rs.getObject("unit_id", UUID.class),
						rs.getString("unit_name"),
						rs.getString("ward_code"),
						toInstant(rs.getTimestamp("ends_at")),
						rs.getString("role_on_duty")),
				params);
		return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
	}

	private static Instant toInstant(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}
}
