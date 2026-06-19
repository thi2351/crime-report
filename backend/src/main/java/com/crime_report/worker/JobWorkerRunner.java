package com.crime_report.worker;

import com.crime_report.shared.job.JobQueue;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Polls Redis job queue and dispatches to module job handlers.
 */
@Component
@Profile("worker")
@EnableScheduling
public class JobWorkerRunner {

	private final JobQueue jobQueue;

	public JobWorkerRunner(JobQueue jobQueue) {
		this.jobQueue = jobQueue;
	}

	@Scheduled(fixedDelayString = "${app.worker.poll-interval-ms:2000}")
	public void poll() {
		// TODO: BRPOP from Redis, route to ProcessUrgencyScoreJob / DispatchCaseJob / ...
	}
}
