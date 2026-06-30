package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.ReportCaseErrors;
import com.crime_report.shared.exception.RoutingErrors;

import java.time.Instant;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.CaseDispatchAuditJdbcRepository;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.reportCase.docEntities.repository.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.domain.RoutingType;
import com.crime_report.modules.reportCase.domain.UnitLevel;
import com.crime_report.modules.reportCase.domain.UnitType;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.modules.reportCase.service.TransferTargetResolver;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.validation.ValidationErrors;

@Service
public class InitiateInvestigationHandoffHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseRoutingRequestJdbcRepository routingRequestRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final CaseDispatchAuditJdbcRepository dispatchAuditRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final TransferTargetResolver transferTargetResolver;
	private final CaseActivityRecorder activityRecorder;

	public InitiateInvestigationHandoffHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseRoutingRequestJdbcRepository routingRequestRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			CaseDispatchAuditJdbcRepository dispatchAuditRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			TransferTargetResolver transferTargetResolver,
			CaseActivityRecorder activityRecorder) {
		this.reportCaseRepository = reportCaseRepository;
		this.routingRequestRepository = routingRequestRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.dispatchAuditRepository = dispatchAuditRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.transferTargetResolver = transferTargetResolver;
		this.activityRecorder = activityRecorder;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status')")
	public UUID handle(InitiateInvestigationHandoffCommand command) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(command.caseId());
		caseAccessPolicy.requireAssignedOfficerForTransfer(user, caseRow);

		validateForInitiate(caseRow, command.caseId());

		PoliceUnitRow fromUnit = policeUnitRepository.requireById(caseRow.handlingUnitId());
		requireWardCapSource(fromUnit);
		PoliceUnitRow toUnit = policeUnitRepository.requireById(command.targetUnitId());
		requireInvestigationTarget(caseRow, toUnit);

		InternalCaseStatus statusBefore = caseRow.internalStatus();
		reportCaseRepository.beginWaitingForTransfer(command.caseId(), command.version());

		UUID routingRequestId = UUID.randomUUID();
		Instant now = Instant.now();
		try {
			routingRequestRepository.insert(
					routingRequestId,
					command.caseId(),
					RoutingType.INVESTIGATION,
					fromUnit.id(),
					toUnit.id(),
					user.id(),
					command.reason().trim(),
					statusBefore,
					now);
		}
		catch (DataIntegrityViolationException ex) {
			if (isPendingRoutingConflict(ex)) {
				throw Errors.badRequest(RoutingErrors.ROUTING_REQUEST_PENDING);
			}
			throw ex;
		}

		dispatchAuditRepository.insert(
				UUID.randomUUID(),
				command.caseId(),
				null,
				null,
				null,
				DispatchAuditReason.OFFICER_INITIATED_INVESTIGATION_HANDOFF.name(),
				null,
				now);

		activityRecorder.recordStatusChangedByOfficer(
				command.caseId(),
				user,
				statusBefore,
				InternalCaseStatus.WAITING_FOR_TRANSFER,
				command.reason().trim(),
				now);
		activityRecorder.recordRoutingRequested(
				command.caseId(),
				user,
				RoutingType.INVESTIGATION,
				fromUnit.id(),
				toUnit.id(),
				command.reason().trim(),
				now);

		return routingRequestId;
	}

	private static void requireWardCapSource(PoliceUnitRow fromUnit) {
		if (fromUnit.unitType() != UnitType.GENERAL_POLICE || fromUnit.unitLevel() != UnitLevel.WARD) {
			throw Errors.badRequest(RoutingErrors.INVALID_ROUTING_TARGET);
		}
	}

	private void requireInvestigationTarget(ReportCaseRow caseRow, PoliceUnitRow toUnit) {
		if (toUnit.unitType() != UnitType.INVESTIGATION_OFFICE) {
			throw Errors.badRequest(ReportCaseErrors.INVESTIGATION_TARGET_NOT_ALLOWED);
		}
		if (!transferTargetResolver.isAllowedInvestigationTarget(caseRow, toUnit.id())) {
			throw Errors.badRequest(ReportCaseErrors.INVESTIGATION_TARGET_NOT_ALLOWED);
		}
	}

	private void validateForInitiate(ReportCaseRow caseRow, UUID caseId) {
		ValidationErrors.create()
				.addIf(caseRow.handlingUnitId() == null, RoutingErrors.ROUTING_SOURCE_UNIT_REQUIRED)
				.addIf(caseRow.internalStatus() != InternalCaseStatus.VERIFYING, RoutingErrors.ROUTING_INVALID_STATUS)
				.addIf(hasPendingRouting(caseRow, caseId), RoutingErrors.ROUTING_REQUEST_PENDING)
				.throwIfAny();
	}

	private boolean hasPendingRouting(ReportCaseRow caseRow, UUID caseId) {
		return routingRequestRepository.existsPendingByCaseId(caseId)
				|| caseRow.internalStatus() == InternalCaseStatus.WAITING_FOR_TRANSFER;
	}

	private static boolean isPendingRoutingConflict(DataIntegrityViolationException ex) {
		String message = ex.getMostSpecificCause().getMessage();
		return message != null && message.toLowerCase().contains("uq_case_routing_pending");
	}
}
