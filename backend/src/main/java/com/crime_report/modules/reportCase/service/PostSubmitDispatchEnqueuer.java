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
	private final UnitQueueRouter unitQueueRouter;

	public PostSubmitDispatchEnqueuer(JobQueue jobQueue, UnitQueueRouter unitQueueRouter) {
		this.jobQueue = jobQueue;
		this.unitQueueRouter = unitQueueRouter;
	}

	public void enqueueAfterCommit(UUID caseId) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					dispatchAfterCommit(caseId);
				}
			});
			return;
		}
		dispatchAfterCommit(caseId);
	}

	private void dispatchAfterCommit(UUID caseId) {
		// Route synchronously so unit queue works when no worker JVM is running (e.g. run-local.ps1).
		// Worker job is idempotent if it runs later in Docker / dev-local worker process.
		unitQueueRouter.routeOnCitizenSubmit(caseId);
		jobQueue.enqueue(new JobPayload(JobType.DISPATCH_CASE, caseId.toString(), null));
	}
}
