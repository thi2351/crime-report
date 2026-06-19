package com.crime_report.shared.job;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("test")
public class NoOpJobQueue implements JobQueue {

	@Override
	public void enqueue(JobPayload job) {
		// no-op for tests
	}
}
