package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.RoutingErrors;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.domain.RoutingType;
import com.crime_report.modules.reportCase.service.CaseRoutingInitiator;
import com.crime_report.modules.reportCase.service.CaseRoutingPolicy;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.validation.ValidationErrors;

@Service
public class InitiateCaseRoutingRequestHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final CaseRoutingPolicy routingPolicy;
	private final CaseRoutingInitiator routingInitiator;

	public InitiateCaseRoutingRequestHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			CaseRoutingPolicy routingPolicy,
			CaseRoutingInitiator routingInitiator) {
		this.reportCaseRepository = reportCaseRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.routingPolicy = routingPolicy;
		this.routingInitiator = routingInitiator;
	}

	@Transactional
	public UUID handle(InitiateCaseRoutingRequestCommand command) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(command.caseId());
		caseAccessPolicy.requireCanInitiateTransfer(user, caseRow);

		validateForInitiate(caseRow);

		PoliceUnitRow fromUnit = policeUnitRepository.requireById(caseRow.handlingUnitId());
		PoliceUnitRow toUnit = policeUnitRepository.requireById(command.targetUnitId());
		requireAllowedTarget(caseRow, fromUnit, toUnit);
		RoutingType routingType = routingPolicy.classify(fromUnit, toUnit, caseRow);
		return routingInitiator.initiate(
				user,
				caseRow,
				command.version(),
				routingType,
				fromUnit.id(),
				toUnit.id(),
				command.reason(),
				DispatchAuditReason.OFFICER_INITIATED_REROUTE);
	}

	private void requireAllowedTarget(ReportCaseRow caseRow, PoliceUnitRow fromUnit, PoliceUnitRow toUnit) {
		var wardTargets = policeUnitRepository.listWardTransferTargets(caseRow.provinceCode(), fromUnit.id());
		var provincialUnit = policeUnitRepository.findProvincialUnit(caseRow.provinceCode()).orElse(null);
		boolean allowed = routingPolicy.listTargetsForCase(caseRow, fromUnit, wardTargets, provincialUnit).stream()
				.anyMatch(target -> target.unit().id().equals(toUnit.id()));
		if (!allowed) {
			throw Errors.badRequest(RoutingErrors.INVALID_ROUTING_TARGET);
		}
	}

	private void validateForInitiate(ReportCaseRow caseRow) {
		ValidationErrors.create()
				.addIf(caseRow.handlingUnitId() == null, RoutingErrors.ROUTING_SOURCE_UNIT_REQUIRED)
				.addIf(routingInitiator.hasPendingRouting(caseRow), RoutingErrors.ROUTING_REQUEST_PENDING)
				.throwIfAny();
	}
}
