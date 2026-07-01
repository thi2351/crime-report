package com.crime_report.modules.urgencyscoring.domain;

import java.util.List;
import java.util.Map;

public final class RuleBasedUrgencyScorer {

	private RuleBasedUrgencyScorer() {
	}

	public static int calculate(
			int baseScore,
			Map<String, Boolean> answers,
			List<UrgencyCriterion> enabledCriteria) {
		int score = baseScore;
		for (UrgencyCriterion criterion : enabledCriteria) {
			if (Boolean.TRUE.equals(answers.get(criterion.code()))) {
				score += criterion.weight();
			}
		}
		return score;
	}

	public static UrgencyLevel toLevel(int score, UrgencyScoringConfig config) {
		if (score >= config.thresholdCritical()) {
			return UrgencyLevel.CRITICAL;
		}
		if (score >= config.thresholdHigh()) {
			return UrgencyLevel.HIGH;
		}
		if (score >= config.thresholdMedium()) {
			return UrgencyLevel.MEDIUM;
		}
		return UrgencyLevel.LOW;
	}

	public static int defaultBaseScoreForLevel(String defaultUrgencyLevel) {
		if (defaultUrgencyLevel == null) {
			return 0;
		}
		return switch (defaultUrgencyLevel.toUpperCase()) {
			case "LOW" -> 0;
			case "MEDIUM" -> 15;
			case "HIGH" -> 35;
			case "CRITICAL" -> 50;
			default -> 0;
		};
	}
}
