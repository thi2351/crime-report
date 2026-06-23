package com.crime_report.modules.dispatch.job;

import com.crime_report.modules.dispatch.service.DispatchCaseAssigner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("worker")
public class DispatchCaseJob {

	private final DispatchCaseAssigner dispatchCaseAssigner;

	public DispatchCaseJob(DispatchCaseAssigner dispatchCaseAssigner) {
		this.dispatchCaseAssigner = dispatchCaseAssigner;
	}

	public void run(UUID caseId) {
		dispatchCaseAssigner.assign(caseId);
	}
}
