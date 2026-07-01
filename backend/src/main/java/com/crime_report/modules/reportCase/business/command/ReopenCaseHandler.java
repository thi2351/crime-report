package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.CaseClosureResultJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.caselocking.service.CaseMutationGuard;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.modules.reportCase.service.ClosureCasePolicy;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class ReopenCaseHandler {

	private final CurrentUserService currentUserService;
	private final ClosureCasePolicy closureCasePolicy;
	private final CaseClosureResultJdbcRepository closureResultRepository;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseActivityRecorder activityRecorder;
	private final CaseMutationGuard mutationGuard;

	public ReopenCaseHandler(
			CurrentUserService currentUserService,
			ClosureCasePolicy closureCasePolicy,
			CaseClosureResultJdbcRepository closureResultRepository,
			ReportCaseJdbcRepository reportCaseRepository,
			CaseActivityRecorder activityRecorder,
			CaseMutationGuard mutationGuard) {
		this.currentUserService = currentUserService;
		this.closureCasePolicy = closureCasePolicy;
		this.closureResultRepository = closureResultRepository;
		this.reportCaseRepository = reportCaseRepository;
		this.activityRecorder = activityRecorder;
		this.mutationGuard = mutationGuard;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status')")
	public void handle(ReopenCaseCommand command) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = closureCasePolicy.requireClosedCaseForReopen(user, command.caseId());
		mutationGuard.requireEditLockAllowed(command.caseId(), user.id(), command.lockToken());

		var activeClosure = closureResultRepository.findActiveByCaseId(command.caseId())
				.orElseThrow(() -> Errors.badRequest(ReportCaseErrors.CLOSURE_RESULT_NOT_FOUND));

		InternalCaseStatus fromStatus = caseRow.internalStatus();
		InternalCaseStatus toStatus = activeClosure.statusAtClose();

		Instant now = Instant.now();
		closureResultRepository.supersedeActive(command.caseId(), now);
		reportCaseRepository.updateStatus(command.caseId(), toStatus, command.version());

		activityRecorder.recordStatusChangedByOfficer(
				command.caseId(), user, fromStatus, toStatus, "Reopened", now);
	}

}
