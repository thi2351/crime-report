package com.crime_report.modules.reportCase.routing;

import com.crime_report.modules.reportCase.activity.CaseActivityRecorder;
import java.time.Instant;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.dispatch.docentities.repository.CaseDispatchAuditJdbcRepository;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.reportCase.routing.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseRow;
import com.crime_report.modules.reportCase.routing.RoutingType;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.RoutingErrors;

/**
 * Opens a pending routing request. Shared by unit transfer and investigation handoff, which each
 * check permissions and targets first. Must run inside the caller's transaction.
 */
@Service
public class CaseRoutingInitiator {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseRoutingRequestJdbcRepository routingRequestRepository;
	private final CaseDispatchAuditJdbcRepository dispatchAuditRepository;
	private final CaseActivityRecorder activityRecorder;

	public CaseRoutingInitiator(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseRoutingRequestJdbcRepository routingRequestRepository,
			CaseDispatchAuditJdbcRepository dispatchAuditRepository,
			CaseActivityRecorder activityRecorder) {
		this.reportCaseRepository = reportCaseRepository;
		this.routingRequestRepository = routingRequestRepository;
		this.dispatchAuditRepository = dispatchAuditRepository;
		this.activityRecorder = activityRecorder;
	}

	public boolean hasPendingRouting(ReportCaseRow caseRow) {
		return routingRequestRepository.existsPendingByCaseId(caseRow.id())
				|| caseRow.internalStatus() == InternalCaseStatus.WAITING_FOR_TRANSFER;
	}

	public UUID initiate(
			CurrentUser user,
			ReportCaseRow caseRow,
			int version,
			RoutingType routingType,
			UUID fromUnitId,
			UUID toUnitId,
			String reason,
			DispatchAuditReason auditReason) {
		UUID caseId = caseRow.id();
		InternalCaseStatus statusBefore = caseRow.internalStatus();
		String trimmedReason = reason.trim();

		reportCaseRepository.beginWaitingForTransfer(caseId, version);

		UUID routingRequestId = UUID.randomUUID();
		Instant now = Instant.now();
		try {
			routingRequestRepository.insert(
					routingRequestId,
					caseId,
					routingType,
					fromUnitId,
					toUnitId,
					user.id(),
					trimmedReason,
					statusBefore,
					now);
		}
		catch (DataIntegrityViolationException ex) {
			if (isPendingRoutingConflict(ex)) {
				throw Errors.badRequest(RoutingErrors.ROUTING_REQUEST_PENDING);
			}
			throw ex;
		}

		dispatchAuditRepository.insert(UUID.randomUUID(), caseId, null, auditReason.name(), now);

		activityRecorder.recordStatusChangedByOfficer(
				caseId, user, statusBefore, InternalCaseStatus.WAITING_FOR_TRANSFER, trimmedReason, now);
		activityRecorder.recordRoutingRequested(
				caseId, user, routingType, fromUnitId, toUnitId, trimmedReason, now);

		return routingRequestId;
	}

	private static boolean isPendingRoutingConflict(DataIntegrityViolationException ex) {
		String message = ex.getMostSpecificCause().getMessage();
		return message != null && message.toLowerCase().contains("uq_case_routing_pending");
	}
}
