package com.crime_report.modules.dispatch.job;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("worker")
public class DispatchCaseJob {

	public void run(UUID caseId) {
		// TODO: PostGIS candidate-first query (see docs dispatch SQL)
	}
}
