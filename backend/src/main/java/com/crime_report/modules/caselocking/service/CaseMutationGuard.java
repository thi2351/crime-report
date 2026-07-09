package com.crime_report.modules.caselocking.service;

import com.crime_report.shared.exception.CaseLockErrors;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class CaseMutationGuard {

	private final CaseLockService lockService;
	private final AssignIntentService assignIntentService;

	public CaseMutationGuard(CaseLockService lockService, AssignIntentService assignIntentService) {
		this.lockService = lockService;
		this.assignIntentService = assignIntentService;
	}

	public void requireEditLockAllowed(UUID caseId, UUID officerId, String lockToken) {
		try {
			lockService.validateOwnerLock(caseId, officerId, lockToken);
		} catch (IllegalStateException ex) {
			if ("NOT_OWNED".equals(ex.getMessage())) {
				throw Errors.locked(CaseLockErrors.LOCK_NOT_OWNED);
			}
			if ("INVALID_TOKEN".equals(ex.getMessage())) {
				throw Errors.badRequest(CaseLockErrors.INVALID_LOCK_TOKEN);
			}
			throw ex;
		}
	}

	public AssignIntentLease openAssignIntent(UUID caseId, UUID commanderId) {
		if (!assignIntentService.tryAcquire(caseId, commanderId)) {
			throw Errors.conflict(ReportCaseErrors.ASSIGN_INTENT_CONFLICT);
		}
		return new AssignIntentLease(caseId, commanderId, assignIntentService);
	}

	public static final class AssignIntentLease implements AutoCloseable {

		private static final Logger LOG = LoggerFactory.getLogger(AssignIntentLease.class);

		private final UUID caseId;
		private final UUID commanderId;
		private final AssignIntentService assignIntentService;
		private boolean released;

		private AssignIntentLease(UUID caseId, UUID commanderId, AssignIntentService assignIntentService) {
			this.caseId = caseId;
			this.commanderId = commanderId;
			this.assignIntentService = assignIntentService;
		}

		@Override
		public void close() {
			if (released) {
				return;
			}
			released = true;
			// Don't let a release failure roll back an already-committed mutation.
			try {
				assignIntentService.release(caseId, commanderId);
			} catch (RuntimeException ex) {
				LOG.warn(
						"Failed to release assign intent lock for case {} (commander {}); it will expire via TTL",
						caseId, commanderId, ex);
			}
		}
	}
}
