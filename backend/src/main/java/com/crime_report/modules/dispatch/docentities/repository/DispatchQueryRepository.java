package com.crime_report.modules.dispatch.docentities.repository;

import com.crime_report.modules.dispatch.domain.EligibleDutyShift;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Repository
public class DispatchQueryRepository {

	private static final RowMapper<EligibleDutyShift> ROW_MAPPER = (rs, rowNum) -> new EligibleDutyShift(
			rs.getObject("id", UUID.class),
			rs.getObject("user_id", UUID.class),
			rs.getObject("unit_id", UUID.class),
			rs.getInt("open_count"));

	private static final String OPEN_CASE_LOAD_PREDICATE = """
		    WHERE rc.assigned_officer_id = ds.user_id
		      AND rc.province_code = ds.province_code
		      AND rc.ward_code = ds.ward_code
		      AND rc.status IN ('NEW', 'VERIFYING')
		      AND rc.deleted_at IS NULL
		""";

	private static final String OPEN_CASE_LOAD_PROVINCE_PREDICATE = """
		    WHERE rc.assigned_officer_id = ds.user_id
		      AND rc.province_code = ds.province_code
		      AND rc.status IN ('NEW', 'VERIFYING')
		      AND rc.deleted_at IS NULL
		""";

	private static final String ELIGIBLE_SHIFT_PREDICATE = """
		WHERE ds.province_code = ?
		  AND ds.ward_code = ?
		  AND ds.role_on_duty = 'DUTY_OFFICER'
		  AND ds.starts_at <= CURRENT_TIMESTAMP
		  AND CURRENT_TIMESTAMP < ds.ends_at
		""";

	private static final String ELIGIBLE_PROVINCE_SHIFT_PREDICATE = """
		WHERE ds.province_code = ?
		  AND ds.ward_code IS NULL
		  AND ds.role_on_duty = 'DUTY_OFFICER'
		  AND ds.starts_at <= CURRENT_TIMESTAMP
		  AND CURRENT_TIMESTAMP < ds.ends_at
		""";

	private static final String INVESTIGATION_OPEN_CASE_LOAD_PREDICATE = """
		    WHERE rc.assigned_officer_id = ds.user_id
		      AND rc.assigned_unit_id = ds.unit_id
		      AND rc.status = 'TRANSFERRED_TO_INVESTIGATION'
		      AND rc.deleted_at IS NULL
		""";

	private static final String ELIGIBLE_INVESTIGATOR_SHIFT_PREDICATE = """
		WHERE ds.unit_id = ?
		  AND ds.role_on_duty = 'INVESTIGATOR'
		  AND ds.starts_at <= CURRENT_TIMESTAMP
		  AND CURRENT_TIMESTAMP < ds.ends_at
		""";

	private static final String ELIGIBLE_INVESTIGATOR_SHIFT_DESK_PREDICATE = """
		WHERE ds.unit_id = ?
		  AND ds.role_on_duty = 'INVESTIGATOR'
		  AND ds.desk_type = ?
		  AND ds.starts_at <= CURRENT_TIMESTAMP
		  AND CURRENT_TIMESTAMP < ds.ends_at
		""";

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

	/**
	 * On-duty investigators in unit {@code unitId}, with investigation-phase open-case load.
	 * When {@code deskType} is non-null, filters by desk; caller may retry without desk if empty.
	 */
	public List<EligibleDutyShift> findEligibleInvestigatorShifts(UUID unitId, String deskType) {
		if (usesH2()) {
			return deskType == null || deskType.isBlank()
					? findEligibleInvestigatorShiftsH2(unitId, ELIGIBLE_INVESTIGATOR_SHIFT_PREDICATE, unitId)
					: findEligibleInvestigatorShiftsH2(unitId, ELIGIBLE_INVESTIGATOR_SHIFT_DESK_PREDICATE, unitId, deskType);
		}
		return deskType == null || deskType.isBlank()
				? findEligibleInvestigatorShiftsPostgres(unitId, ELIGIBLE_INVESTIGATOR_SHIFT_PREDICATE, unitId)
				: findEligibleInvestigatorShiftsPostgres(unitId, ELIGIBLE_INVESTIGATOR_SHIFT_DESK_PREDICATE, unitId, deskType);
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
