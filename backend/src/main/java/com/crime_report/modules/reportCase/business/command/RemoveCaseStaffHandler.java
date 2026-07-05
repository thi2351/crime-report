package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.service.CommanderStaffPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.CaseAssignmentJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseAssignmentRole;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class RemoveCaseStaffHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAssignmentJdbcRepository caseAssignmentRepository;
	private final CurrentUserService currentUserService;
	private final CommanderStaffPolicy commanderStaffPolicy;
	private final CaseActivityRecorder activityRecorder;

	public RemoveCaseStaffHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAssignmentJdbcRepository caseAssignmentRepository,
			CurrentUserService currentUserService,
			CommanderStaffPolicy commanderStaffPolicy,
			CaseActivityRecorder activityRecorder) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseAssignmentRepository = caseAssignmentRepository;
		this.currentUserService = currentUserService;
		this.commanderStaffPolicy = commanderStaffPolicy;
		this.activityRecorder = activityRecorder;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:assign')")
	public void handle(RemoveCaseStaffCommand command) {
		CurrentUser commander = currentUserService.requireCurrentUser();
		ReportCaseRow caseRow = reportCaseRepository.requireById(command.caseId());
		commanderStaffPolicy.requireCanManageStaff(commander, caseRow);

		var role = caseAssignmentRepository.findActiveRole(command.caseId(), command.userId())
				.orElseThrow(() -> Errors.badRequest(ReportCaseErrors.STAFF_USER_NOT_FOUND));
		if (role == CaseAssignmentRole.PRIMARY) {
			throw Errors.badRequest(ReportCaseErrors.CANNOT_REMOVE_PRIMARY);
		}

		Instant occurredAt = Instant.now();
		int removed = caseAssignmentRepository.softRemove(command.caseId(), command.userId(), occurredAt);
		if (removed == 0) {
			throw Errors.badRequest(ReportCaseErrors.STAFF_USER_NOT_FOUND);
		}
		activityRecorder.recordStaffRemoved(command.caseId(), commander, command.userId(), occurredAt);
	}
}
