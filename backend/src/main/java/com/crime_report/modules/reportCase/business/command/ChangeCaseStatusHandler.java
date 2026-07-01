package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.ReportCaseErrors;

import java.time.Instant;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.caselocking.service.CaseMutationGuard;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseStatusTransition;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.shared.exception.Errors;

@Service
public class ChangeCaseStatusHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final CaseActivityRecorder activityRecorder;
	private final CaseMutationGuard mutationGuard;

	public ChangeCaseStatusHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			CaseActivityRecorder activityRecorder,
			CaseMutationGuard mutationGuard) {
		this.reportCaseRepository = reportCaseRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.activityRecorder = activityRecorder;
		this.mutationGuard = mutationGuard;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status')")
	public void handle(ChangeCaseStatusCommand command) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(command.caseId());
		caseAccessPolicy.requireCanViewByUnit(user, caseRow);

		if (command.toStatus() == InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION) {
			throw Errors.badRequest(ReportCaseErrors.INVESTIGATION_HANDOFF_REQUIRES_ACCEPT);
		}

		if (command.toStatus() == InternalCaseStatus.RESOLVED
				|| command.toStatus() == InternalCaseStatus.SPAM) {
			throw Errors.badRequest(ReportCaseErrors.CLOSE_REQUIRES_CLOSE_ENDPOINT);
		}

		caseAccessPolicy.requireCaseStaff(user, caseRow);
		mutationGuard.requireEditLockAllowed(command.caseId(), user.id(), command.lockToken());

		InternalCaseStatus fromStatus = caseRow.internalStatus();
		CaseStatusTransition.validateOrBadRequest(fromStatus, command.toStatus());
		Instant now = Instant.now();
		reportCaseRepository.updateStatus(command.caseId(), command.toStatus(), command.version());
		activityRecorder.recordStatusChangedByOfficer(
				command.caseId(),
				user,
				fromStatus,
				command.toStatus(),
				command.reason(),
				now);
	}
}
