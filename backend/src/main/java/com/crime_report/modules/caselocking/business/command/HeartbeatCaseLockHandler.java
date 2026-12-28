package com.crime_report.modules.caselocking.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.caselocking.service.CaseLockException;
import com.crime_report.modules.caselocking.service.CaseLockService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

@Service
public class HeartbeatCaseLockHandler {

	private final CaseLockService lockService;
	private final CurrentUserService currentUserService;

	public HeartbeatCaseLockHandler(CaseLockService lockService, CurrentUserService currentUserService) {
		this.lockService = lockService;
		this.currentUserService = currentUserService;
	}

	@PreAuthorize("hasAuthority('case_lock:acquire')")
	public void handle(HeartbeatCaseLockCommand command) {
		try {
			lockService.heartbeat(
					command.caseId(), currentUserService.requireCurrentUser().id(), command.lockToken());
		} catch (CaseLockException ex) {
			throw ex.toHttpError();
		}
	}
}
