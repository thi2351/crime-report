package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.ReportCaseErrors;
import com.crime_report.shared.exception.RoutingErrors;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.domain.RoutingType;
import com.crime_report.modules.reportCase.domain.UnitLevel;
import com.crime_report.modules.reportCase.domain.UnitType;
import com.crime_report.modules.reportCase.service.CaseRoutingInitiator;
import com.crime_report.modules.reportCase.service.TransferTargetResolver;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.validation.ValidationErrors;

@Service
public class InitiateInvestigationHandoffHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final TransferTargetResolver transferTargetResolver;
	private final CaseRoutingInitiator routingInitiator;

	public InitiateInvestigationHandoffHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			TransferTargetResolver transferTargetResolver,
			CaseRoutingInitiator routingInitiator) {
		this.reportCaseRepository = reportCaseRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.transferTargetResolver = transferTargetResolver;
		this.routingInitiator = routingInitiator;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status')")
	public UUID handle(InitiateInvestigationHandoffCommand command) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(command.caseId());
		caseAccessPolicy.requireAssignedOfficerForTransfer(user, caseRow);

		validateForInitiate(caseRow);

		PoliceUnitRow fromUnit = policeUnitRepository.requireById(caseRow.handlingUnitId());
		requireWardCapSource(fromUnit);
		PoliceUnitRow toUnit = policeUnitRepository.requireById(command.targetUnitId());
		requireInvestigationTarget(caseRow, toUnit);

		return routingInitiator.initiate(
				user,
				caseRow,
				command.version(),
				RoutingType.INVESTIGATION,
				fromUnit.id(),
				toUnit.id(),
				command.reason(),
				DispatchAuditReason.OFFICER_INITIATED_INVESTIGATION_HANDOFF);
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

	private void validateForInitiate(ReportCaseRow caseRow) {
		ValidationErrors.create()
				.addIf(caseRow.handlingUnitId() == null, RoutingErrors.ROUTING_SOURCE_UNIT_REQUIRED)
				.addIf(caseRow.internalStatus() != InternalCaseStatus.VERIFYING, RoutingErrors.ROUTING_INVALID_STATUS)
				.addIf(routingInitiator.hasPendingRouting(caseRow), RoutingErrors.ROUTING_REQUEST_PENDING)
				.throwIfAny();
	}
}
