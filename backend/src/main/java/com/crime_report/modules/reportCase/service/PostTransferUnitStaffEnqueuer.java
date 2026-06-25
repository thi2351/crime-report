package com.crime_report.modules.reportCase.service;

import com.crime_report.shared.job.JobPayload;
import com.crime_report.shared.job.JobQueue;
import com.crime_report.shared.job.JobType;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

@Component
public class PostTransferUnitStaffEnqueuer {

	private final JobQueue jobQueue;

	public PostTransferUnitStaffEnqueuer(JobQueue jobQueue) {
		this.jobQueue = jobQueue;
	}

	public void enqueueAfterCommit(UUID caseId) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					enqueueUnitStaff(caseId);
				}
			});
			return;
		}
		enqueueUnitStaff(caseId);
	}

	private void enqueueUnitStaff(UUID caseId) {
		jobQueue.enqueue(new JobPayload(JobType.UNIT_STAFF_CASE, caseId.toString(), null));
	}
}
