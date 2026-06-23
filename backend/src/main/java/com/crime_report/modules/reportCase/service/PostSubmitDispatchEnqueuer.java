package com.crime_report.modules.reportCase.service;

import com.crime_report.shared.job.JobPayload;
import com.crime_report.shared.job.JobQueue;
import com.crime_report.shared.job.JobType;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

@Component
public class PostSubmitDispatchEnqueuer {

	private final JobQueue jobQueue;

	public PostSubmitDispatchEnqueuer(JobQueue jobQueue) {
		this.jobQueue = jobQueue;
	}

	public void enqueueAfterCommit(UUID caseId) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					enqueueDispatch(caseId);
				}
			});
			return;
		}
		enqueueDispatch(caseId);
	}

	private void enqueueDispatch(UUID caseId) {
		jobQueue.enqueue(new JobPayload(JobType.DISPATCH_CASE, caseId.toString(), null));
	}
}
