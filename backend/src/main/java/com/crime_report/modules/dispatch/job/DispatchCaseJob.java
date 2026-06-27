package com.crime_report.modules.dispatch.job;

import com.crime_report.modules.reportCase.service.UnitQueueRouter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("worker")
public class DispatchCaseJob {

	private final UnitQueueRouter unitQueueRouter;

	public DispatchCaseJob(UnitQueueRouter unitQueueRouter) {
		this.unitQueueRouter = unitQueueRouter;
	}

	public void run(UUID caseId) {
		unitQueueRouter.routeOnCitizenSubmit(caseId);
	}
}
