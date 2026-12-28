package com.crime_report.modules.reportCase.lifecycle;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.UUID;

@Component
public class PostSubmitDispatchEnqueuer {

	private final UnitQueueRouter unitQueueRouter;

	public PostSubmitDispatchEnqueuer(UnitQueueRouter unitQueueRouter) {
		this.unitQueueRouter = unitQueueRouter;
	}

	public void dispatchAfterCommit(UUID caseId) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					routeAfterCommit(caseId);
				}
			});
			return;
		}
		routeAfterCommit(caseId);
	}

	private void routeAfterCommit(UUID caseId) {
		unitQueueRouter.routeOnCitizenSubmit(caseId);
	}
}
