package com.crime_report.modules.urgencyscoring.docentities.repository;

import com.crime_report.modules.urgencyscoring.domain.UrgencyCriterion;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class UrgencyCriterionJdbcRepository {

	private static final RowMapper<UrgencyCriterion> ROW_MAPPER = (rs, rowNum) -> new UrgencyCriterion(
			rs.getString("criterion_code"),
			rs.getString("label"),
			rs.getString("question_text"),
			rs.getInt("weight"),
			rs.getInt("sort_order"),
			rs.getBoolean("is_active"),
			rs.getTimestamp("updated_at").toInstant());

	private final JdbcTemplate jdbc;

	public UrgencyCriterionJdbcRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<UrgencyCriterion> findAllOrderBySortOrder() {
		return jdbc.query(
				"""
				SELECT criterion_code, label, question_text, weight, sort_order, is_active, updated_at
				FROM urgency_scoring_criteria
				ORDER BY sort_order, criterion_code
				""",
				ROW_MAPPER);
	}

	public Optional<UrgencyCriterion> findByCode(String code) {
		var rows = jdbc.query(
				"""
				SELECT criterion_code, label, question_text, weight, sort_order, is_active, updated_at
				FROM urgency_scoring_criteria
				WHERE criterion_code = ?
				""",
				ROW_MAPPER,
				code);
		return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
	}

	public boolean existsByCode(String code) {
		Integer count = jdbc.queryForObject(
				"SELECT COUNT(*) FROM urgency_scoring_criteria WHERE criterion_code = ?",
				Integer.class,
				code);
		return count != null && count > 0;
	}

	public void insert(UrgencyCriterion criterion) {
		jdbc.update(
				"""
				INSERT INTO urgency_scoring_criteria (
				    criterion_code, label, question_text, weight, sort_order, is_active, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?)
				""",
				criterion.code(),
				criterion.label(),
				criterion.questionText(),
				criterion.weight(),
				criterion.sortOrder(),
				criterion.active(),
				java.sql.Timestamp.from(criterion.updatedAt()));
	}

	public void update(UrgencyCriterion criterion) {
		jdbc.update(
				"""
				UPDATE urgency_scoring_criteria
				SET label = ?, question_text = ?, weight = ?, sort_order = ?, is_active = ?, updated_at = ?
				WHERE criterion_code = ?
				""",
				criterion.label(),
				criterion.questionText(),
				criterion.weight(),
				criterion.sortOrder(),
				criterion.active(),
				java.sql.Timestamp.from(criterion.updatedAt()),
				criterion.code());
	}

	public List<UrgencyCriterion> findActiveEnabledForCategory(java.util.UUID categoryId) {
		return jdbc.query(
				"""
				SELECT c.criterion_code, c.label, c.question_text, c.weight, c.sort_order, c.is_active, c.updated_at
				FROM urgency_scoring_criteria c
				INNER JOIN crime_category_urgency_criteria m
				    ON m.criterion_code = c.criterion_code
				WHERE m.category_id = ?
				  AND c.is_active = TRUE
				ORDER BY c.sort_order, c.criterion_code
				""",
				ROW_MAPPER,
				categoryId);
	}

	public List<UrgencyCriterion> findActiveForCitizen(java.util.UUID categoryId) {
		return findActiveEnabledForCategory(categoryId);
	}
}
