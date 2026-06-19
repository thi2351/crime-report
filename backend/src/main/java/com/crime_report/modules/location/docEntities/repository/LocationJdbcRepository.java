package com.crime_report.modules.location.docEntities.repository;

import com.crime_report.modules.location.webModels.ProvinceItem;
import com.crime_report.modules.location.webModels.WardItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class LocationJdbcRepository {

	private final JdbcTemplate jdbc;

	public LocationJdbcRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<ProvinceItem> listProvinces() {
		return jdbc.query("""
				SELECT id, name, CAST(id AS VARCHAR) AS code, type
				FROM provinces
				ORDER BY name
				""", (rs, rowNum) -> new ProvinceItem(
				rs.getInt("id"),
				rs.getString("name"),
				rs.getString("code"),
				rs.getString("type")));
	}

	public List<WardItem> listWardsByProvinceId(int provinceId) {
		return jdbc.query("""
				SELECT id, name, CAST(id AS VARCHAR) AS code, slug, type
				FROM wards
				WHERE province_id = ?
				ORDER BY name
				""", (rs, rowNum) -> new WardItem(
				rs.getInt("id"),
				rs.getString("name"),
				rs.getString("code"),
				rs.getString("slug"),
				rs.getString("type")), provinceId);
	}

	public Optional<ProvinceItem> findProvinceByCode(String provinceCode) {
		List<ProvinceItem> rows = jdbc.query("""
				SELECT id, name, CAST(id AS VARCHAR) AS code, type
				FROM provinces
				WHERE CAST(id AS VARCHAR) = ?
				""", (rs, rowNum) -> new ProvinceItem(
				rs.getInt("id"),
				rs.getString("name"),
				rs.getString("code"),
				rs.getString("type")), provinceCode.trim());
		return rows.stream().findFirst();
	}

	public Optional<WardItem> findWardByCodeInProvince(String wardCode, String provinceCode) {
		List<WardItem> rows = jdbc.query("""
				SELECT w.id, w.name, CAST(w.id AS VARCHAR) AS code, w.slug, w.type
				FROM wards w
				INNER JOIN provinces p ON p.id = w.province_id
				WHERE CAST(w.id AS VARCHAR) = ? AND CAST(p.id AS VARCHAR) = ?
				""", (rs, rowNum) -> new WardItem(
				rs.getInt("id"),
				rs.getString("name"),
				rs.getString("code"),
				rs.getString("slug"),
				rs.getString("type")), wardCode.trim(), provinceCode.trim());
		return rows.stream().findFirst();
	}
}
