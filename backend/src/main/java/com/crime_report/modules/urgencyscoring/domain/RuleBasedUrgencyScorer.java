package com.crime_report.modules.urgencyscoring.domain;

import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;

public final class RuleBasedUrgencyScorer {

	private RuleBasedUrgencyScorer() {
	}

	public static int calculate(SubmitReportCaseCommand.UrgencyAnswers answers) {
		int score = 0;
		if (answers.hasWeapon()) {
			score += 40;
		}
		if (answers.isHappeningNow()) {
			score += 30;
		}
		if (answers.hasInjuredPeople()) {
			score += 30;
		}
		return score;
	}

	public static UrgencyLevel toLevel(int score) {
		if (score >= 80) {
			return UrgencyLevel.CRITICAL;
		}
		if (score >= 50) {
			return UrgencyLevel.HIGH;
		}
		if (score >= 25) {
			return UrgencyLevel.MEDIUM;
		}
		return UrgencyLevel.LOW;
	}
}
