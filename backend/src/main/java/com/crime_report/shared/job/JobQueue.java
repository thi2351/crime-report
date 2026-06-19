package com.crime_report.shared.job;

public interface JobQueue {

	void enqueue(JobPayload job);
}
