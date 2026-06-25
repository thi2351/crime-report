package com.crime_report.modules.reportCase.business.command;

import java.time.Instant;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.CaseStatusHistoryJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseStatusTransition;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.service.PostTransferUnitStaffEnqueuer;
import com.crime_report.shared.exception.Errors;

@Service
public class ChangeCaseStatusHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseStatusHistoryJdbcRepository caseStatusHistoryRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final PostTransferUnitStaffEnqueuer postTransferUnitStaffEnqueuer;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;

	public ChangeCaseStatusHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseStatusHistoryJdbcRepository caseStatusHistoryRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			PostTransferUnitStaffEnqueuer postTransferUnitStaffEnqueuer,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseStatusHistoryRepository = caseStatusHistoryRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.postTransferUnitStaffEnqueuer = postTransferUnitStaffEnqueuer;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status') or hasAuthority('report_case:mark_spam')")
	public void handle(ChangeCaseStatusCommand command) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(command.caseId());
		caseAccessPolicy.requireJurisdiction(user, caseRow);

		if (command.toStatus() == InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION) {
			handleTransferToInvestigation(user, caseRow, command);
			return;
		}

		if (command.toStatus() == InternalCaseStatus.SPAM) {
			if (!user.hasRole(RoleCode.DUTY_OFFICER)
					&& !user.hasRole(RoleCode.COMMANDER)
					&& !user.hasRole(RoleCode.ADMIN)) {
				throw new org.springframework.security.access.AccessDeniedException("Cannot mark spam");
			}
		}

		InternalCaseStatus fromStatus = caseRow.internalStatus();
		CaseStatusTransition.validateOrBadRequest(fromStatus, command.toStatus());
		reportCaseRepository.updateStatus(command.caseId(), command.toStatus(), command.version());
		insertHistory(user, command, fromStatus);
	}

	private void handleTransferToInvestigation(
			CurrentUser user, ReportCaseRow caseRow, ChangeCaseStatusCommand command) {
		caseAccessPolicy.requireAssignedOfficerForTransfer(user, caseRow);
		if (command.assignedUnitId() == null) {
			throw Errors.badRequest(Errors.ASSIGNED_UNIT_REQUIRED);
		}
		policeUnitRepository.requireActive(command.assignedUnitId());

		InternalCaseStatus fromStatus = caseRow.internalStatus();
		CaseStatusTransition.validateOrBadRequest(fromStatus, command.toStatus());

		reportCaseRepository.transferToInvestigation(
				command.caseId(), command.assignedUnitId(), command.version());
		insertHistory(user, command, fromStatus);
		postTransferUnitStaffEnqueuer.enqueueAfterCommit(command.caseId());
	}

	private void insertHistory(CurrentUser user, ChangeCaseStatusCommand command, InternalCaseStatus fromStatus) {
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
