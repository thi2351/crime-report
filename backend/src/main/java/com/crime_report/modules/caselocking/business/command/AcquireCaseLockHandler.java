package com.crime_report.modules.caselocking.business.command;

import com.crime_report.modules.caselocking.service.CaseLockService;
import org.springframework.stereotype.Service;

@Service
public class AcquireCaseLockHandler {

	private final CaseLockService lockService;

	public AcquireCaseLockHandler(CaseLockService lockService) {
		this.lockService = lockService;
	}

	public AcquireCaseLockResult handle(AcquireCaseLockCommand command) {
		return lockService.tryAcquire(command.caseId(), command.officerId());
	}
}
