package com.crime_report.modules.reportCase.business.query;

import com.crime_report.shared.exception.RoutingErrors;

import java.util.List;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.TransferTargetResolver;
import com.crime_report.modules.reportCase.webModels.InvestigationTargetUnitResponse;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.validation.ValidationErrors;

@Service
public class GetInvestigationTargetUnitsQueryHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final TransferTargetResolver transferTargetResolver;

	public GetInvestigationTargetUnitsQueryHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			TransferTargetResolver transferTargetResolver) {
		this.reportCaseRepository = reportCaseRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.transferTargetResolver = transferTargetResolver;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('report_case:read')")
	public List<InvestigationTargetUnitResponse> handle(UUID caseId) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(caseId);
		caseAccessPolicy.requireAssignedOfficerForTransfer(user, caseRow);

		ValidationErrors.create()
				.addIf(caseRow.internalStatus() != InternalCaseStatus.VERIFYING, RoutingErrors.ROUTING_INVALID_STATUS)
				.throwIfAny();

		return transferTargetResolver.findInvestigationTargetsWithScope(caseRow).stream()
				.map(InvestigationTargetUnitResponse::from)
				.toList();
	}
}
