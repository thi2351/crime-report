package com.crime_report.modules.reportCase.business.query;

import com.crime_report.shared.exception.RoutingErrors;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.service.CaseRoutingPolicy;
import com.crime_report.modules.reportCase.service.TransferTargetResolver;
import com.crime_report.modules.reportCase.webModels.PoliceUnitSummaryResponse;
import com.crime_report.modules.reportCase.webModels.RoutingTargetOptionResponse;
import com.crime_report.modules.reportCase.webModels.RoutingTargetUnitsResponse;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.validation.ValidationErrors;

@Service
public class GetRoutingTargetUnitsQueryHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseRoutingRequestJdbcRepository routingRequestRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final CaseRoutingPolicy routingPolicy;
	private final TransferTargetResolver transferTargetResolver;

	public GetRoutingTargetUnitsQueryHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseRoutingRequestJdbcRepository routingRequestRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			CaseRoutingPolicy routingPolicy,
			TransferTargetResolver transferTargetResolver) {
		this.reportCaseRepository = reportCaseRepository;
		this.routingRequestRepository = routingRequestRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.routingPolicy = routingPolicy;
		this.transferTargetResolver = transferTargetResolver;
	}

	@Transactional(readOnly = true)
	public RoutingTargetUnitsResponse handle(UUID caseId) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(caseId);
		caseAccessPolicy.requireAssignedOfficerForTransfer(user, caseRow);

		validateCanListTargets(caseRow, caseId);

		PoliceUnitRow fromUnit = policeUnitRepository.requireById(caseRow.handlingUnitId());
		var wardTargets = policeUnitRepository.listWardTransferTargets(caseRow.provinceCode(), fromUnit.id());
		var provincialUnit = policeUnitRepository.findProvincialUnit(caseRow.provinceCode()).orElse(null);

		List<RoutingTargetOptionResponse> targets = routingPolicy
				.listTargetsForCase(caseRow, fromUnit, wardTargets, provincialUnit)
				.stream()
				.map(target -> RoutingTargetOptionResponse.from(target.unit(), target.routingType()))
				.toList();

		List<PoliceUnitSummaryResponse> recommendedInvestigationUnits = transferTargetResolver
				.findInvestigationTargets(caseRow)
				.stream()
				.map(PoliceUnitSummaryResponse::from)
				.toList();

		return new RoutingTargetUnitsResponse(targets, recommendedInvestigationUnits);
	}

	private void validateCanListTargets(ReportCaseRow caseRow, UUID caseId) {
		ValidationErrors.create()
				.addIf(caseRow.handlingUnitId() == null, RoutingErrors.ROUTING_SOURCE_UNIT_REQUIRED)
				.addIf(hasPendingRouting(caseRow, caseId), RoutingErrors.ROUTING_REQUEST_PENDING)
				.throwIfAny();
	}

	private boolean hasPendingRouting(ReportCaseRow caseRow, UUID caseId) {
		return routingRequestRepository.existsPendingByCaseId(caseId)
				|| caseRow.internalStatus() == InternalCaseStatus.WAITING_FOR_TRANSFER;
	}
}
