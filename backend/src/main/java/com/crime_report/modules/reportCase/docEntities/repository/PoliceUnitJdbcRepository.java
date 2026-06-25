package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.shared.exception.Errors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PoliceUnitJdbcRepository {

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
			throw Errors.badRequest(Errors.POLICE_UNIT_NOT_FOUND);
		}
	}

	public List<PoliceUnitRow> listActiveInScope(String provinceCode, String wardCode) {
		StringBuilder sql = new StringBuilder("""
				SELECT id, code, name, unit_type, province_code, ward_code
				FROM police_units
				WHERE is_active = TRUE AND province_code = ?
				""");
		List<Object> params = new ArrayList<>();
		params.add(provinceCode);
		if (wardCode != null && !wardCode.isBlank()) {
			sql.append(" AND (ward_code IS NULL OR ward_code = ?)");
			params.add(wardCode);
		}
		sql.append(" ORDER BY name");
		return jdbc.query(
				sql.toString(),
				(rs, rowNum) -> new PoliceUnitRow(
						rs.getObject("id", UUID.class),
						rs.getString("code"),
						rs.getString("name"),
						rs.getString("unit_type"),
						rs.getString("province_code"),
						rs.getString("ward_code")),
				params.toArray());
	}

	public List<PoliceUnitRow> listWardTransferTargets(String provinceCode, UUID excludeUnitId) {
		return jdbc.query(
				"""
				SELECT id, code, name, unit_type, province_code, ward_code
				FROM police_units
				WHERE is_active = TRUE
				  AND province_code = ?
				  AND ward_code IS NOT NULL
				  AND id <> ?
				ORDER BY name
				""",
				(rs, rowNum) -> new PoliceUnitRow(
						rs.getObject("id", UUID.class),
						rs.getString("code"),
						rs.getString("name"),
						rs.getString("unit_type"),
						rs.getString("province_code"),
						rs.getString("ward_code")),
				provinceCode,
				excludeUnitId);
	}

	public Optional<PoliceUnitRow> findProvincialUnit(String provinceCode) {
		var rows = jdbc.query(
				"""
				SELECT id, code, name, unit_type, province_code, ward_code
				FROM police_units
				WHERE is_active = TRUE
				  AND province_code = ?
				  AND ward_code IS NULL
				ORDER BY name
				LIMIT 1
				""",
				(rs, rowNum) -> new PoliceUnitRow(
						rs.getObject("id", UUID.class),
						rs.getString("code"),
						rs.getString("name"),
						rs.getString("unit_type"),
						rs.getString("province_code"),
						rs.getString("ward_code")),
				provinceCode);
		return rows.stream().findFirst();
	}

	public Optional<PoliceUnitRow> findById(UUID unitId) {
		var rows = jdbc.query(
				"""
				SELECT id, code, name, unit_type, province_code, ward_code
				FROM police_units WHERE id = ? AND is_active = TRUE
				""",
				(rs, rowNum) -> new PoliceUnitRow(
						rs.getObject("id", UUID.class),
						rs.getString("code"),
						rs.getString("name"),
						rs.getString("unit_type"),
						rs.getString("province_code"),
						rs.getString("ward_code")),
				unitId);
		return rows.stream().findFirst();
	}

	public PoliceUnitRow requireById(UUID unitId) {
		return findById(unitId).orElseThrow(() -> Errors.badRequest(Errors.POLICE_UNIT_NOT_FOUND));
	}

	public List<PoliceUnitRow> listAllActive() {
		return jdbc.query(
				"""
				SELECT id, code, name, unit_type, province_code, ward_code
				FROM police_units
				WHERE is_active = TRUE
				ORDER BY province_code, name
				""",
				(rs, rowNum) -> new PoliceUnitRow(
						rs.getObject("id", UUID.class),
						rs.getString("code"),
						rs.getString("name"),
						rs.getString("unit_type"),
						rs.getString("province_code"),
						rs.getString("ward_code")));
	}
}
