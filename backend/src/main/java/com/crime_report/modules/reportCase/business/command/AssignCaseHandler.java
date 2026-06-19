package com.crime_report.modules.reportCase.business.command;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;

@Service
public class AssignCaseHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;

	public AssignCaseHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy) {
		this.reportCaseRepository = reportCaseRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:assign')")
	public void handle(AssignCaseCommand command) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(command.caseId());
		caseAccessPolicy.requireJurisdiction(user, caseRow);
		// TODO: verify lock, version; UPDATE ... WHERE version = :currentVersion
	}
}
