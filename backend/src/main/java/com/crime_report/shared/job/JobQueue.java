package com.crime_report.shared.job;

import java.util.Optional;

public interface JobQueue {

	void enqueue(JobPayload job);

	default Optional<JobPayload> poll() {
		return Optional.empty();
	}
}
