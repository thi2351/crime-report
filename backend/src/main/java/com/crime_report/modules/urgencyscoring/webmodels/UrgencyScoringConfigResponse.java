package com.crime_report.modules.urgencyscoring.webmodels;

import com.crime_report.modules.urgencyscoring.domain.UrgencyScoringConfig;

public record UrgencyScoringConfigResponse(
		int thresholdCritical,
		int thresholdHigh,
		int thresholdMedium) {

	public static UrgencyScoringConfigResponse from(UrgencyScoringConfig config) {
		return new UrgencyScoringConfigResponse(
				config.thresholdCritical(),
				config.thresholdHigh(),
				config.thresholdMedium());
	}
}
