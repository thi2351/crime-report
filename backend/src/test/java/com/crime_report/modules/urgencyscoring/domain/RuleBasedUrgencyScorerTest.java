package com.crime_report.modules.urgencyscoring.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RuleBasedUrgencyScorerTest {

	private static final List<UrgencyCriterion> DEFAULT_CRITERIA = List.of(
			new UrgencyCriterion("HAS_WEAPON", "", "", 40, 1, true, Instant.EPOCH),
			new UrgencyCriterion("IS_HAPPENING_NOW", "", "", 30, 2, true, Instant.EPOCH),
			new UrgencyCriterion("HAS_INJURED_PEOPLE", "", "", 30, 3, true, Instant.EPOCH));

	@Test
	void zeroBaseWithAllCriteriaMatchesDefaultWeights() {
		var config = UrgencyScoringConfig.defaults();
		var answers = Map.of(
				"HAS_WEAPON", true,
				"IS_HAPPENING_NOW", true,
				"HAS_INJURED_PEOPLE", true);

		int score = RuleBasedUrgencyScorer.calculate(0, answers, DEFAULT_CRITERIA);

		assertThat(score).isEqualTo(100);
		assertThat(RuleBasedUrgencyScorer.toLevel(score, config)).isEqualTo(UrgencyLevel.CRITICAL);
	}

	@Test
	void categoryBaseAddsToCriterionWeights() {
		var config = UrgencyScoringConfig.defaults();
		var answers = Map.of(
				"HAS_WEAPON", true,
				"IS_HAPPENING_NOW", false,
				"HAS_INJURED_PEOPLE", false);

		int score = RuleBasedUrgencyScorer.calculate(35, answers, DEFAULT_CRITERIA);

		assertThat(score).isEqualTo(75);
		assertThat(RuleBasedUrgencyScorer.toLevel(score, config)).isEqualTo(UrgencyLevel.HIGH);
	}

	@Test
	void socialOrderMaxScoreIsCritical() {
		var config = UrgencyScoringConfig.defaults();
		var answers = Map.of(
				"HAS_WEAPON", true,
				"IS_HAPPENING_NOW", true,
				"HAS_INJURED_PEOPLE", true);

		int score = RuleBasedUrgencyScorer.calculate(15, answers, DEFAULT_CRITERIA);

		assertThat(score).isEqualTo(115);
		assertThat(RuleBasedUrgencyScorer.toLevel(score, config)).isEqualTo(UrgencyLevel.CRITICAL);
	}

	@Test
	void noCriteriaYieldsBaseOnly() {
		var config = UrgencyScoringConfig.defaults();
		var answers = Map.of(
				"HAS_WEAPON", false,
				"IS_HAPPENING_NOW", false,
				"HAS_INJURED_PEOPLE", false);

		int score = RuleBasedUrgencyScorer.calculate(15, answers, DEFAULT_CRITERIA);

		assertThat(score).isEqualTo(15);
		assertThat(RuleBasedUrgencyScorer.toLevel(score, config)).isEqualTo(UrgencyLevel.LOW);
	}

	@Test
	void customThresholdsMapScoreToLevel() {
		var config = new UrgencyScoringConfig(90, 60, 30);

		assertThat(RuleBasedUrgencyScorer.toLevel(89, config)).isEqualTo(UrgencyLevel.HIGH);
		assertThat(RuleBasedUrgencyScorer.toLevel(90, config)).isEqualTo(UrgencyLevel.CRITICAL);
	}
}
