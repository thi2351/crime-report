package com.crime_report.modules.urgencyscoring.docentities.repository;

import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;
import com.crime_report.modules.urgencyscoring.domain.UrgencyScoringConfig;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;

@Repository
public class UrgencyScoringConfigJdbcRepository {

	private final JdbcTemplate jdbc;

	public UrgencyScoringConfigJdbcRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public UrgencyScoringConfig loadConfig() {
		UrgencyScoringConfig defaults = UrgencyScoringConfig.defaults();
		Map<UrgencyLevel, Integer> thresholds = new EnumMap<>(UrgencyLevel.class);
		jdbc.query(
				"SELECT urgency_level, min_score FROM urgency_level_thresholds",
				(rs, rowNum) -> {
					thresholds.put(UrgencyLevel.valueOf(rs.getString("urgency_level")), rs.getInt("min_score"));
					return null;
				});

		return new UrgencyScoringConfig(
				thresholds.getOrDefault(UrgencyLevel.CRITICAL, defaults.thresholdCritical()),
				thresholds.getOrDefault(UrgencyLevel.HIGH, defaults.thresholdHigh()),
				thresholds.getOrDefault(UrgencyLevel.MEDIUM, defaults.thresholdMedium()));
	}

	public void updateLevelThreshold(UrgencyLevel level, int minScore, Instant updatedAt) {
		jdbc.update(
				"""
				UPDATE urgency_level_thresholds
				SET min_score = ?, updated_at = ?
				WHERE urgency_level = ?
				""",
				minScore,
				java.sql.Timestamp.from(updatedAt),
				level.name());
	}
}
