package com.crime_report.modules.caselocking.business.command;

import com.crime_report.modules.caselocking.service.CaseLockService;
import com.crime_report.shared.exception.CaseLockErrors;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

@Service
public class ReleaseCaseLockHandler {

	private final CaseLockService lockService;

	public ReleaseCaseLockHandler(CaseLockService lockService) {
		this.lockService = lockService;
	}

	@PreAuthorize("hasAuthority('case_lock:acquire')")
	public void handle(ReleaseCaseLockCommand command) {
		release(command);
	}

	/** Unauthenticated counterpart for the browser's unload beacon; lockToken is the credential, same as {@link #handle}. */
	public void handleBeacon(ReleaseCaseLockCommand command) {
		release(command);
	}

	private void release(ReleaseCaseLockCommand command) {
		try {
			lockService.release(command.caseId(), command.officerId(), command.lockToken());
		} catch (IllegalStateException ex) {
			if ("NOT_FOUND".equals(ex.getMessage())) {
				throw Errors.badRequest(CaseLockErrors.LOCK_NOT_FOUND);
			}
			if ("NOT_OWNED".equals(ex.getMessage())) {
				throw Errors.forbidden(CaseLockErrors.LOCK_NOT_OWNED);
			}
			if ("INVALID_TOKEN".equals(ex.getMessage())) {
				throw Errors.badRequest(CaseLockErrors.INVALID_LOCK_TOKEN);
			}
			throw ex;
		}
	}
}
