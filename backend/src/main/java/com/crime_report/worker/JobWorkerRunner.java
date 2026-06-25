package com.crime_report.worker;

import com.crime_report.modules.dispatch.job.DispatchCaseJob;
import com.crime_report.modules.dispatch.job.UnitStaffCaseJob;
import com.crime_report.shared.job.JobPayload;
import com.crime_report.shared.job.JobQueue;
import com.crime_report.shared.job.JobType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Polls Redis job queue and dispatches to module job handlers.
 */
@Component
@Profile("worker")
@EnableScheduling
public class JobWorkerRunner {

	private static final Logger log = LoggerFactory.getLogger(JobWorkerRunner.class);

	private final JobQueue jobQueue;
	private final DispatchCaseJob dispatchCaseJob;
	private final UnitStaffCaseJob unitStaffCaseJob;

	public JobWorkerRunner(
			JobQueue jobQueue,
			DispatchCaseJob dispatchCaseJob,
			UnitStaffCaseJob unitStaffCaseJob) {
		this.jobQueue = jobQueue;
		this.dispatchCaseJob = dispatchCaseJob;
		this.unitStaffCaseJob = unitStaffCaseJob;
	}

	@Scheduled(fixedDelayString = "${app.worker.poll-interval-ms:2000}")
	public void poll() {
		jobQueue.poll().ifPresent(this::processJobSafely);
	}

	private void processJobSafely(JobPayload job) {
		try {
			processJob(job);
		}
		catch (IllegalArgumentException ex) {
			log.warn("Skipping job with invalid payload: type={} referenceId={}", job.type(), job.referenceId(), ex);
		}
		catch (Exception ex) {
			log.error("Job failed, re-enqueueing: type={} referenceId={}", job.type(), job.referenceId(), ex);
			jobQueue.enqueue(job);
		}
	}

	private void processJob(JobPayload job) {
		if (job.type() == JobType.DISPATCH_CASE) {
			dispatchCaseJob.run(UUID.fromString(job.referenceId()));
			return;
		}
		if (job.type() == JobType.UNIT_STAFF_CASE) {
			unitStaffCaseJob.run(UUID.fromString(job.referenceId()));
		}
	}
}
