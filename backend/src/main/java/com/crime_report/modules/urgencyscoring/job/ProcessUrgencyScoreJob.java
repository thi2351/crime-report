package com.crime_report.modules.urgencyscoring.job;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("worker")
public class ProcessUrgencyScoreJob {

	public void run(UUID caseId) {
		// TODO: load case, apply RuleBasedUrgencyScorer, update report_cases (internal only)
	}
}
