package com.crime_report.modules.urgencyscoring.docEntities.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class CategoryUrgencyCriterionJdbcRepository {

	private final JdbcTemplate jdbc;

	public CategoryUrgencyCriterionJdbcRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<String> findEnabledCodesByCategoryId(UUID categoryId) {
		return jdbc.queryForList(
				"""
				SELECT criterion_code
				FROM crime_category_urgency_criteria
				WHERE category_id = ?
				ORDER BY criterion_code
				""",
				String.class,
				categoryId);
	}

	public void replaceEnabledCodes(UUID categoryId, List<String> criterionCodes) {
		jdbc.update("DELETE FROM crime_category_urgency_criteria WHERE category_id = ?", categoryId);
		for (String code : criterionCodes) {
			jdbc.update(
					"""
					INSERT INTO crime_category_urgency_criteria (category_id, criterion_code)
					VALUES (?, ?)
					""",
					categoryId,
					code);
		}
	}

	public void enableAllActiveCriteriaForCategory(UUID categoryId) {
		jdbc.update(
				"""
				INSERT INTO crime_category_urgency_criteria (category_id, criterion_code)
				SELECT ?, criterion_code FROM urgency_scoring_criteria WHERE is_active = TRUE
				""",
				categoryId);
	}

	public void enableCriterionForAllCategories(String criterionCode) {
		jdbc.update(
				"""
				INSERT INTO crime_category_urgency_criteria (category_id, criterion_code)
				SELECT cc.id, ?
				FROM crime_categories cc
				WHERE NOT EXISTS (
					SELECT 1 FROM crime_category_urgency_criteria m
					WHERE m.category_id = cc.id AND m.criterion_code = ?
				)
				""",
				criterionCode,
				criterionCode);
	}
}
