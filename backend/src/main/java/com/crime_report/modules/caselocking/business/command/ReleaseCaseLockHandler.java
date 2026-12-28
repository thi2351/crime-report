package com.crime_report.modules.caselocking.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.caselocking.service.CaseLockException;
import com.crime_report.modules.caselocking.service.CaseLockService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class ReleaseCaseLockHandler {

	private final CaseLockService lockService;
	private final CurrentUserService currentUserService;

	public ReleaseCaseLockHandler(CaseLockService lockService, CurrentUserService currentUserService) {
		this.lockService = lockService;
		this.currentUserService = currentUserService;
	}

	@PreAuthorize("hasAuthority('case_lock:acquire')")
	public void handle(ReleaseCaseLockCommand command) {
		release(command.caseId(), currentUserService.requireCurrentUser().id(), command.lockToken());
	}

	/** Unauthenticated counterpart for the browser's unload beacon; lockToken is the credential. */
	public void handleBeacon(ReleaseCaseLockBeaconCommand command) {
		release(command.caseId(), command.officerId(), command.lockToken());
	}

	private void release(UUID caseId, UUID officerId, String lockToken) {
		try {
			lockService.release(caseId, officerId, lockToken);
		} catch (CaseLockException ex) {
			throw ex.toHttpError();
		}
	}
}
