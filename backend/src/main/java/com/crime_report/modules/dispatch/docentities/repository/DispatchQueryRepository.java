package com.crime_report.modules.dispatch.docentities.repository;

import com.crime_report.modules.dispatch.domain.ActiveDutyShift;
import com.crime_report.modules.dispatch.domain.EligibleDutyShift;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class DispatchQueryRepository {

	private static final RowMapper<EligibleDutyShift> ROW_MAPPER = (rs, rowNum) -> new EligibleDutyShift(
			rs.getObject("id", UUID.class),
			rs.getObject("user_id", UUID.class),
			rs.getObject("unit_id", UUID.class),
			rs.getInt("open_count"));

	private static final String OPEN_CASE_LOAD_PREDICATE = """
		    WHERE EXISTS (
		              SELECT 1
		              FROM case_assignments ca
		              WHERE ca.case_id = rc.id
		                AND ca.user_id = ds.user_id
		                AND ca.assignment_role = 'PRIMARY'
		                AND ca.removed_at IS NULL
		          )
		      AND rc.province_code = ds.province_code
		      AND rc.ward_code = ds.ward_code
		      AND rc.status IN ('NEW', 'VERIFYING')
		      AND rc.deleted_at IS NULL
		""";

	private static final String OPEN_CASE_LOAD_PROVINCE_PREDICATE = """
		    WHERE EXISTS (
		              SELECT 1
		              FROM case_assignments ca
		              WHERE ca.case_id = rc.id
		                AND ca.user_id = ds.user_id
		                AND ca.assignment_role = 'PRIMARY'
		                AND ca.removed_at IS NULL
		          )
		      AND rc.province_code = ds.province_code
		      AND rc.status IN ('NEW', 'VERIFYING')
		      AND rc.deleted_at IS NULL
		""";

	private static final String ACTIVE_SHIFT_WINDOW =
			"ds.starts_at <= CURRENT_TIMESTAMP AND CURRENT_TIMESTAMP < ds.ends_at";

	// ::varchar: province_code/ward_code are INTEGER in Postgres but JDBC binds these String params
	// as varchar (no bare int=varchar operator); the cast also keeps H2's VARCHAR columns working.
	private static final String ELIGIBLE_SHIFT_PREDICATE = """
		WHERE ds.province_code::varchar = ?
		  AND ds.ward_code::varchar = ?
		  AND ds.role_on_duty = 'DUTY_OFFICER'
		"""
			+ " AND " + ACTIVE_SHIFT_WINDOW;

	private static final String ELIGIBLE_PROVINCE_SHIFT_PREDICATE = """
		WHERE ds.province_code::varchar = ?
		  AND ds.ward_code IS NULL
		  AND ds.role_on_duty = 'DUTY_OFFICER'
		"""
			+ " AND " + ACTIVE_SHIFT_WINDOW;

	private static final String INVESTIGATION_OPEN_CASE_LOAD_PREDICATE = """
		    WHERE EXISTS (
		              SELECT 1
		              FROM case_assignments ca
		              WHERE ca.case_id = rc.id
		                AND ca.user_id = ds.user_id
		                AND ca.assignment_role = 'PRIMARY'
		                AND ca.removed_at IS NULL
		          )
		      AND rc.handling_unit_id = ds.unit_id
		      AND rc.status = 'TRANSFERRED_TO_INVESTIGATION'
		      AND rc.deleted_at IS NULL
		""";

	private static final String ELIGIBLE_INVESTIGATOR_SHIFT_PREDICATE = """
		WHERE ds.unit_id = ?
		  AND ds.role_on_duty = 'INVESTIGATOR'
		"""
			+ " AND " + ACTIVE_SHIFT_WINDOW;

	private final JdbcTemplate jdbc;

	public DispatchQueryRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public List<EligibleDutyShift> findEligibleDutyShifts(String provinceCode, String wardCode) {
		if (usesH2()) {
			return findEligibleDutyShiftsH2(provinceCode, wardCode);
		}
		return findEligibleDutyShiftsPostgres(provinceCode, wardCode);
	}

	/** Province-level on-duty officers ({@code ward_code IS NULL}) — used when a ward escalates to province. */
	public List<EligibleDutyShift> findEligibleProvinceDutyShifts(String provinceCode) {
		if (usesH2()) {
			return findEligibleProvinceDutyShiftsH2(provinceCode);
		}
		return findEligibleProvinceDutyShiftsPostgres(provinceCode);
	}

	/** On-duty investigators in unit {@code unitId}, with investigation-phase open-case load. */
	public List<EligibleDutyShift> findEligibleInvestigatorShifts(UUID unitId) {
		if (usesH2()) {
			return findEligibleInvestigatorShiftsH2(unitId, ELIGIBLE_INVESTIGATOR_SHIFT_PREDICATE, unitId);
		}
		return findEligibleInvestigatorShiftsPostgres(unitId, ELIGIBLE_INVESTIGATOR_SHIFT_PREDICATE, unitId);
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

	private List<EligibleDutyShift> findEligibleInvestigatorShiftsPostgres(
			UUID unitId, String shiftPredicate, Object... shiftParams) {
		return jdbc.query(
				"""
				SELECT ds.id, ds.user_id, ds.unit_id,
				       COALESCE(load.open_count, 0) AS open_count
				FROM duty_shifts ds
				LEFT JOIN LATERAL (
				    SELECT COUNT(*) AS open_count
				    FROM report_cases rc
				"""
						+ INVESTIGATION_OPEN_CASE_LOAD_PREDICATE
						+ """
				) load ON TRUE
				"""
						+ shiftPredicate,
				ROW_MAPPER,
				shiftParams);
	}

	private List<EligibleDutyShift> findEligibleInvestigatorShiftsH2(
			UUID unitId, String shiftPredicate, Object... shiftParams) {
		return jdbc.query(
				"""
				SELECT ds.id, ds.user_id, ds.unit_id,
				       COALESCE((
				           SELECT COUNT(*)
				           FROM report_cases rc
				"""
						+ INVESTIGATION_OPEN_CASE_LOAD_PREDICATE
						+ """
				       ), 0) AS open_count
				FROM duty_shifts ds
				"""
						+ shiftPredicate,
				ROW_MAPPER,
				shiftParams);
	}

	/** PostgreSQL: LATERAL — count open cases per eligible shift, scoped to shift ward. */
	private List<EligibleDutyShift> findEligibleDutyShiftsPostgres(String provinceCode, String wardCode) {
		return jdbc.query(
				"""
				SELECT ds.id, ds.user_id, ds.unit_id,
				       COALESCE(load.open_count, 0) AS open_count
				FROM duty_shifts ds
				LEFT JOIN LATERAL (
				    SELECT COUNT(*) AS open_count
				    FROM report_cases rc
				"""
						+ OPEN_CASE_LOAD_PREDICATE
						+ """
				) load ON TRUE
				"""
						+ ELIGIBLE_SHIFT_PREDICATE,
				ROW_MAPPER,
				provinceCode,
				wardCode);
	}

	/**
	 * H2 has no LATERAL — correlated scalar subquery is equivalent for per-shift COUNT.
	 */
	private List<EligibleDutyShift> findEligibleDutyShiftsH2(String provinceCode, String wardCode) {
		return jdbc.query(
				"""
				SELECT ds.id, ds.user_id, ds.unit_id,
				       COALESCE((
				           SELECT COUNT(*)
				           FROM report_cases rc
				"""
						+ OPEN_CASE_LOAD_PREDICATE
						+ """
				       ), 0) AS open_count
				FROM duty_shifts ds
				"""
						+ ELIGIBLE_SHIFT_PREDICATE,
				ROW_MAPPER,
				provinceCode,
				wardCode);
	}

	private List<EligibleDutyShift> findEligibleProvinceDutyShiftsPostgres(String provinceCode) {
		return jdbc.query(
				"""
				SELECT ds.id, ds.user_id, ds.unit_id,
				       COALESCE(load.open_count, 0) AS open_count
				FROM duty_shifts ds
				LEFT JOIN LATERAL (
				    SELECT COUNT(*) AS open_count
				    FROM report_cases rc
				"""
						+ OPEN_CASE_LOAD_PROVINCE_PREDICATE
						+ """
				) load ON TRUE
				"""
						+ ELIGIBLE_PROVINCE_SHIFT_PREDICATE,
				ROW_MAPPER,
				provinceCode);
	}

	private List<EligibleDutyShift> findEligibleProvinceDutyShiftsH2(String provinceCode) {
		return jdbc.query(
				"""
				SELECT ds.id, ds.user_id, ds.unit_id,
				       COALESCE((
				           SELECT COUNT(*)
				           FROM report_cases rc
				"""
						+ OPEN_CASE_LOAD_PROVINCE_PREDICATE
						+ """
				       ), 0) AS open_count
				FROM duty_shifts ds
				"""
						+ ELIGIBLE_PROVINCE_SHIFT_PREDICATE,
				ROW_MAPPER,
				provinceCode);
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
