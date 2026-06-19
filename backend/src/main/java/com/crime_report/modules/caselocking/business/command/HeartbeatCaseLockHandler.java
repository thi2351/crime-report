package com.crime_report.modules.caselocking.business.command;

import com.crime_report.modules.caselocking.service.CaseLockService;
import org.springframework.stereotype.Service;

@Service
public class HeartbeatCaseLockHandler {

	private final CaseLockService lockService;

	public HeartbeatCaseLockHandler(CaseLockService lockService) {
		this.lockService = lockService;
	}

	public void handle(HeartbeatCaseLockCommand command) {
		lockService.heartbeat(command.caseId(), command.officerId(), command.lockToken());
	}
}
