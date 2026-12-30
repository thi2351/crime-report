package com.crime_report.modules.caselocking.business.query;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.caselocking.service.CaseLockService;
import com.crime_report.modules.caselocking.webmodels.CaseLockStatusResponse;
import com.crime_report.modules.reportCase.lifecycle.CaseAccessPolicy;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseJdbcRepository;
import org.springframework.stereotype.Service;

@Service
public class GetCaseLockStatusQueryHandler {

	private final CaseLockService lockService;
	private final CurrentUserService currentUserService;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAccessPolicy caseAccessPolicy;

	public GetCaseLockStatusQueryHandler(
			CaseLockService lockService,
			CurrentUserService currentUserService,
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAccessPolicy caseAccessPolicy) {
		this.lockService = lockService;
		this.currentUserService = currentUserService;
		this.reportCaseRepository = reportCaseRepository;
		this.caseAccessPolicy = caseAccessPolicy;
	}

	public CaseLockStatusResponse handle(GetCaseLockStatusQuery query) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(query.caseId());
		caseAccessPolicy.requireCanViewInternalCase(user, caseRow);
		return lockService.getStatus(query.caseId())
				.map(status -> new CaseLockStatusResponse(
						status.lockedByOfficerId(),
						status.lockedAt(),
						status.expiresAt(),
						null))
				.orElseGet(CaseLockStatusResponse::unlocked);
	}
}
