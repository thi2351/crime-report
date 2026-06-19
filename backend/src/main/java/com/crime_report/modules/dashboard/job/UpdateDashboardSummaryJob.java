package com.crime_report.modules.dashboard.job;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("worker")
public class UpdateDashboardSummaryJob {

	public void run() {
		// TODO: refresh dashboard aggregates
	}
}
