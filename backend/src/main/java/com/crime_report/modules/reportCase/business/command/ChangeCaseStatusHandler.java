package com.crime_report.modules.reportCase.business.command;

import java.time.Instant;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.CaseStatusHistoryJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseStatusTransition;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;

@Service
public class ChangeCaseStatusHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseStatusHistoryJdbcRepository caseStatusHistoryRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;

	public ChangeCaseStatusHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseStatusHistoryJdbcRepository caseStatusHistoryRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseStatusHistoryRepository = caseStatusHistoryRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status') or hasAuthority('report_case:mark_spam')")
	public void handle(ChangeCaseStatusCommand command) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(command.caseId());
		caseAccessPolicy.requireJurisdiction(user, caseRow);

		if (command.toStatus() == InternalCaseStatus.SPAM) {
			if (!user.hasRole(RoleCode.DUTY_OFFICER)
					&& !user.hasRole(RoleCode.COMMANDER)
					&& !user.hasRole(RoleCode.ADMIN)) {
				throw new org.springframework.security.access.AccessDeniedException("Cannot mark spam");
			}
		}

		InternalCaseStatus fromStatus = caseRow.internalStatus();
		CaseStatusTransition.validate(fromStatus, command.toStatus());
		// TODO: verify Redis lock before persisting
		reportCaseRepository.updateStatus(command.caseId(), command.toStatus(), command.version());
		caseStatusHistoryRepository.insert(
				UUID.randomUUID(),
				command.caseId(),
				fromStatus.name(),
				command.toStatus().name(),
				command.reason(),
				user.id(),
				Instant.now());
	}
}
