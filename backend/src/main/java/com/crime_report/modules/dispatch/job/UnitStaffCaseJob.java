package com.crime_report.modules.dispatch.job;

import com.crime_report.modules.dispatch.service.UnitStaffCaseAssigner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("worker")
public class UnitStaffCaseJob {

	private final UnitStaffCaseAssigner unitStaffCaseAssigner;

	public UnitStaffCaseJob(UnitStaffCaseAssigner unitStaffCaseAssigner) {
		this.unitStaffCaseAssigner = unitStaffCaseAssigner;
	}

	public void run(UUID caseId) {
		unitStaffCaseAssigner.assign(caseId);
	}
}
