package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.reportCase.service.CaseStaffTargetValidator;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.service.CommanderStaffPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.business.query.GetInternalReportCaseDetailQueryHandler;
import com.crime_report.modules.reportCase.docEntities.repository.CaseAssignmentJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseAssignmentRole;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.modules.reportCase.webModels.InternalReportCaseDetailResponse;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AddCaseStaffHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAssignmentJdbcRepository caseAssignmentRepository;
	private final CurrentUserService currentUserService;
	private final CommanderStaffPolicy commanderStaffPolicy;
	private final CaseStaffTargetValidator staffTargetValidator;
	private final CaseActivityRecorder activityRecorder;
	private final GetInternalReportCaseDetailQueryHandler detailHandler;

	public AddCaseStaffHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAssignmentJdbcRepository caseAssignmentRepository,
			CurrentUserService currentUserService,
			CommanderStaffPolicy commanderStaffPolicy,
			CaseStaffTargetValidator staffTargetValidator,
			CaseActivityRecorder activityRecorder,
			GetInternalReportCaseDetailQueryHandler detailHandler) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseAssignmentRepository = caseAssignmentRepository;
		this.currentUserService = currentUserService;
		this.commanderStaffPolicy = commanderStaffPolicy;
		this.staffTargetValidator = staffTargetValidator;
		this.activityRecorder = activityRecorder;
		this.detailHandler = detailHandler;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:assign')")
	public InternalReportCaseDetailResponse handle(AddCaseStaffCommand command) {
		CurrentUser commander = currentUserService.requireCurrentUser();
		ReportCaseRow caseRow = reportCaseRepository.requireById(command.caseId());
		commanderStaffPolicy.requireCanManageStaff(commander, caseRow);
		requireSupportingRoleOnly(command.assignmentRole());
		staffTargetValidator.requireActiveInternalUser(command.userId());
		requireNotAlreadyAssigned(command.caseId(), command.userId());

		Instant occurredAt = Instant.now();
		caseAssignmentRepository.insertSupporting(
				command.caseId(), command.userId(), commander.id(), occurredAt);
		activityRecorder.recordStaffAdded(command.caseId(), commander, command.userId(), occurredAt);
		return detailHandler.handle(command.caseId());
	}

	private static void requireSupportingRoleOnly(String assignmentRole) {
		if (assignmentRole != null && CaseAssignmentRole.PRIMARY.name().equalsIgnoreCase(assignmentRole)) {
			throw Errors.badRequest(ReportCaseErrors.CANNOT_ADD_PRIMARY_VIA_STAFF);
		}
	}

	private void requireNotAlreadyAssigned(UUID caseId, UUID userId) {
		if (caseAssignmentRepository.isActiveStaff(caseId, userId)) {
			throw Errors.badRequest(ReportCaseErrors.STAFF_ALREADY_ASSIGNED);
		}
	}
}
