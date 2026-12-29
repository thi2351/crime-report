package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.reportCase.lifecycle.CommanderStaffPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.caselocking.service.CaseMutationGuard;
import com.crime_report.modules.reportCase.lifecycle.CaseAssignmentJdbcRepository;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseRow;
import com.crime_report.modules.reportCase.activity.CaseActivityRecorder;
import com.crime_report.modules.reportCase.lifecycle.CaseStaffTargetValidator;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class AssignCaseHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAssignmentJdbcRepository caseAssignmentRepository;
	private final CurrentUserService currentUserService;
	private final CommanderStaffPolicy commanderStaffPolicy;
	private final CaseStaffTargetValidator staffTargetValidator;
	private final CaseActivityRecorder activityRecorder;
	private final CaseMutationGuard mutationGuard;

	public AssignCaseHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAssignmentJdbcRepository caseAssignmentRepository,
			CurrentUserService currentUserService,
			CommanderStaffPolicy commanderStaffPolicy,
			CaseStaffTargetValidator staffTargetValidator,
			CaseActivityRecorder activityRecorder,
			CaseMutationGuard mutationGuard) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseAssignmentRepository = caseAssignmentRepository;
		this.currentUserService = currentUserService;
		this.commanderStaffPolicy = commanderStaffPolicy;
		this.staffTargetValidator = staffTargetValidator;
		this.activityRecorder = activityRecorder;
		this.mutationGuard = mutationGuard;
	}

	@Transactional
	public void handle(AssignCaseCommand command) {
		CurrentUser commander = currentUserService.requireCurrentUser();
		try (var intent = mutationGuard.openAssignIntent(command.caseId(), commander.id())) {
			ReportCaseRow caseRow = reportCaseRepository.requireById(command.caseId());
			commanderStaffPolicy.requireCanManageStaff(commander, caseRow);
			staffTargetValidator.requireActiveInternalUser(command.assignedOfficerId());
			requireNotSamePrimary(caseRow, command.assignedOfficerId());

			UUID previousPrimary = caseRow.primaryOfficerId();
			Instant occurredAt = Instant.now();

			int updated = reportCaseRepository.assignPrimaryOfficer(
					command.caseId(), command.assignedOfficerId(), command.version(), occurredAt);
			if (updated == 0) {
				throw Errors.badRequest(ReportCaseErrors.REPORT_CASE_VERSION_CONFLICT);
			}

			if (previousPrimary != null) {
				caseAssignmentRepository.softRemove(command.caseId(), previousPrimary, occurredAt);
			}
			if (caseAssignmentRepository.isActiveStaff(command.caseId(), command.assignedOfficerId())) {
				caseAssignmentRepository.softRemove(command.caseId(), command.assignedOfficerId(), occurredAt);
			}
			caseAssignmentRepository.insertPrimary(
					command.caseId(), command.assignedOfficerId(), commander.id(), occurredAt);

			if (previousPrimary == null) {
				activityRecorder.recordCommanderPrimaryAssigned(
						command.caseId(), commander, command.assignedOfficerId(), occurredAt);
				if (caseRow.internalStatus() == InternalCaseStatus.NEW) {
					activityRecorder.recordStatusChangedByOfficer(
							command.caseId(),
							commander,
							InternalCaseStatus.NEW,
							InternalCaseStatus.VERIFYING,
							null,
							occurredAt);
				}
			}
			else {
				activityRecorder.recordPrimaryReassigned(
						command.caseId(), commander, previousPrimary, command.assignedOfficerId(), occurredAt);
			}
		}
	}

	private static void requireNotSamePrimary(ReportCaseRow caseRow, UUID assignedOfficerId) {
		if (Objects.equals(caseRow.primaryOfficerId(), assignedOfficerId)) {
			throw Errors.badRequest(ReportCaseErrors.STAFF_ALREADY_ASSIGNED);
		}
	}
}
