package com.crime_report.modules.caselocking.business.command;

import com.crime_report.modules.caselocking.service.CaseLockService;
import org.springframework.stereotype.Service;

@Service
public class ReleaseCaseLockHandler {

	private final CaseLockService lockService;

	public ReleaseCaseLockHandler(CaseLockService lockService) {
		this.lockService = lockService;
	}

	public void handle(ReleaseCaseLockCommand command) {
		lockService.release(command.caseId(), command.officerId(), command.lockToken());
	}
}
