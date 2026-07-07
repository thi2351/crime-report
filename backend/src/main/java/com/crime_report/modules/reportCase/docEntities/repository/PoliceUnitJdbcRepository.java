package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.shared.exception.ReportCaseErrors;

import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.modules.reportCase.domain.UnitLevel;
import com.crime_report.modules.reportCase.domain.UnitType;
import com.crime_report.shared.exception.Errors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * province_code/ward_code equality filters below cast the column to {@code ::varchar}: the columns
 * are INTEGER in Postgres (V28) but JDBC binds the incoming String param as varchar, so a bare
 * {@code =} has no matching operator. Casting the column keeps this working against the H2 test
 * schema too, where these columns are still VARCHAR.
 */
@Repository
public class PoliceUnitJdbcRepository {

	private static final String UNIT_SELECT = """
			id, code, name, unit_level, unit_type, parent_unit_id, province_code, ward_code
			""";

	private static final RowMapper<PoliceUnitRow> UNIT_ROW_MAPPER = PoliceUnitJdbcRepository::mapRow;

	private final JdbcTemplate jdbc;

	public PoliceUnitJdbcRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public void requireActive(UUID unitId) {
		Long count = jdbc.queryForObject(
				"""
				SELECT COUNT(*) FROM police_units
				WHERE id = ? AND is_active = TRUE
				""",
				Long.class,
				unitId);
		if (count == null || count == 0) {
			throw Errors.badRequest(ReportCaseErrors.POLICE_UNIT_NOT_FOUND);
		}
	}

	public List<PoliceUnitRow> listActiveInScope(String provinceCode, String wardCode) {
		StringBuilder sql = new StringBuilder("""
				SELECT %s
				FROM police_units
				WHERE is_active = TRUE AND province_code::varchar = ?
				""".formatted(UNIT_SELECT));
		List<Object> params = new ArrayList<>();
		params.add(provinceCode);
		if (wardCode != null && !wardCode.isBlank()) {
			sql.append(" AND (ward_code IS NULL OR ward_code::varchar = ?)");
			params.add(wardCode);
		}
		sql.append(" ORDER BY name");
		return jdbc.query(sql.toString(), UNIT_ROW_MAPPER, params.toArray());
	}

	public List<PoliceUnitRow> listWardTransferTargets(String provinceCode, UUID excludeUnitId) {
		return jdbc.query(
				"""
				SELECT %s
				FROM police_units
				WHERE is_active = TRUE
				  AND province_code::varchar = ?
				  AND ward_code IS NOT NULL
				  AND unit_level = 'WARD'
				  AND unit_type = 'GENERAL_POLICE'
				  AND id <> ?
				ORDER BY name
				""".formatted(UNIT_SELECT),
				UNIT_ROW_MAPPER,
				provinceCode,
				excludeUnitId);
	}

	public Optional<PoliceUnitRow> findProvincialUnit(String provinceCode) {
		var rows = jdbc.query(
				"""
				SELECT %s
				FROM police_units
				WHERE is_active = TRUE
				  AND province_code::varchar = ?
				  AND unit_level = 'PROVINCE'
				  AND unit_type = 'GENERAL_POLICE'
				ORDER BY name
				LIMIT 1
				""".formatted(UNIT_SELECT),
				UNIT_ROW_MAPPER,
				provinceCode);
		return rows.stream().findFirst();
	}

	public Optional<PoliceUnitRow> findActiveWardGeneralPoliceUnit(String provinceCode, String wardCode) {
		var rows = jdbc.query(
				"""
				SELECT %s
				FROM police_units
				WHERE is_active = TRUE
				  AND province_code::varchar = ?
				  AND ward_code::varchar = ?
				  AND unit_level = 'WARD'
				  AND unit_type = 'GENERAL_POLICE'
				LIMIT 1
				""".formatted(UNIT_SELECT),
				UNIT_ROW_MAPPER,
				provinceCode,
				wardCode);
		return rows.stream().findFirst();
	}

	public Optional<PoliceUnitRow> findById(UUID unitId) {
		var rows = jdbc.query(
				"""
				SELECT %s
				FROM police_units WHERE id = ? AND is_active = TRUE
				""".formatted(UNIT_SELECT),
				UNIT_ROW_MAPPER,
				unitId);
		return rows.stream().findFirst();
	}

	public PoliceUnitRow requireById(UUID unitId) {
		return findById(unitId).orElseThrow(() -> Errors.badRequest(ReportCaseErrors.POLICE_UNIT_NOT_FOUND));
	}

	public List<PoliceUnitRow> listAllActive() {
		return jdbc.query(
				"""
				SELECT %s
				FROM police_units
				WHERE is_active = TRUE
				ORDER BY province_code, name
				""".formatted(UNIT_SELECT),
				UNIT_ROW_MAPPER);
	}

	public Optional<PoliceUnitRow> findWardGeneralInvestigationOffice(String provinceCode, String wardCode) {
		if (provinceCode == null || provinceCode.isBlank() || wardCode == null || wardCode.isBlank()) {
			return Optional.empty();
		}
		var rows = jdbc.query(
				"""
				SELECT %s
				FROM police_units
				WHERE is_active = TRUE
				  AND province_code::varchar = ?
				  AND ward_code::varchar = ?
				  AND unit_level = 'WARD'
				  AND unit_type = 'INVESTIGATION_OFFICE'
				LIMIT 1
				""".formatted(UNIT_SELECT),
				UNIT_ROW_MAPPER,
				provinceCode,
				wardCode);
		return rows.stream().findFirst();
	}

	/** Investigation offices in province linked to crime category via junction table (Story 11.5). */
	public List<PoliceUnitRow> listInvestigationUnitsByCategory(UUID categoryId, String provinceCode) {
		return jdbc.query(
				"""
				SELECT pu.id, pu.code, pu.name, pu.unit_level, pu.unit_type, pu.parent_unit_id,
				       pu.province_code, pu.ward_code
				FROM police_units pu
				INNER JOIN police_unit_crime_categories pucc ON pucc.unit_id = pu.id
				WHERE pucc.category_id = ?
				  AND pu.is_active = TRUE
				  AND pu.unit_type = 'INVESTIGATION_OFFICE'
				  AND pu.province_code::varchar = ?
				ORDER BY pu.unit_level DESC, pu.name
				""",
				UNIT_ROW_MAPPER,
				categoryId,
				provinceCode);
	}

	private static PoliceUnitRow mapRow(ResultSet rs, int rowNum) throws SQLException {
		return new PoliceUnitRow(
				rs.getObject("id", UUID.class),
				rs.getString("code"),
				rs.getString("name"),
				UnitLevel.valueOf(rs.getString("unit_level")),
				UnitType.valueOf(rs.getString("unit_type")),
				rs.getObject("parent_unit_id", UUID.class),
				rs.getString("province_code"),
				rs.getString("ward_code"));
	}
}
