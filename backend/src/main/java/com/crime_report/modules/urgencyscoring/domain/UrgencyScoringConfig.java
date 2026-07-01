package com.crime_report.modules.urgencyscoring.domain;

public record UrgencyScoringConfig(
		int thresholdCritical,
		int thresholdHigh,
		int thresholdMedium) {

	public static UrgencyScoringConfig defaults() {
		return new UrgencyScoringConfig(80, 50, 25);
	}
}
