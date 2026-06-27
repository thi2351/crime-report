package com.crime_report.modules.reportCase.business.query;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.webModels.PoliceUnitSummaryResponse;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.validation.ValidationErrors;

@Service
public class GetInvestigationTargetUnitsQueryHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final DispatchQueryRepository dispatchQueryRepository;

	public GetInvestigationTargetUnitsQueryHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			PoliceUnitJdbcRepository policeUnitRepository,
			DispatchQueryRepository dispatchQueryRepository) {
		this.reportCaseRepository = reportCaseRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.policeUnitRepository = policeUnitRepository;
		this.dispatchQueryRepository = dispatchQueryRepository;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('report_case:read')")
	public List<PoliceUnitSummaryResponse> handle(UUID caseId) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(caseId);
		caseAccessPolicy.requireAssignedOfficerForTransfer(user, caseRow);

		ValidationErrors.create()
				.addIf(caseRow.internalStatus() != InternalCaseStatus.VERIFYING, Errors.ROUTING_INVALID_STATUS)
				.throwIfAny();

		Set<UUID> staffedUnitIds =
				dispatchQueryRepository.findUnitIdsWithOnDutyInvestigators(caseRow.provinceCode());

		return policeUnitRepository.listActiveInScope(caseRow.provinceCode(), null).stream()
				.filter(unit -> staffedUnitIds.contains(unit.id()))
				.map(PoliceUnitSummaryResponse::from)
				.toList();
	}
}
