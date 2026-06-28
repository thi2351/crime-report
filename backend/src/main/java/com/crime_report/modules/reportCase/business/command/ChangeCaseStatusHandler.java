package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.ReportCaseErrors;

import java.time.Instant;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseStatusTransition;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.modules.reportCase.service.PostTransferUnitStaffEnqueuer;
import com.crime_report.modules.reportCase.service.TransferTargetResolver;
import com.crime_report.shared.exception.Errors;

@Service
public class ChangeCaseStatusHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final PostTransferUnitStaffEnqueuer postTransferUnitStaffEnqueuer;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final DispatchQueryRepository dispatchQueryRepository;
	private final TransferTargetResolver transferTargetResolver;
	private final CaseActivityRecorder activityRecorder;

	public ChangeCaseStatusHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			PostTransferUnitStaffEnqueuer postTransferUnitStaffEnqueuer,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			DispatchQueryRepository dispatchQueryRepository,
			TransferTargetResolver transferTargetResolver,
			CaseActivityRecorder activityRecorder) {
		this.reportCaseRepository = reportCaseRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.postTransferUnitStaffEnqueuer = postTransferUnitStaffEnqueuer;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.dispatchQueryRepository = dispatchQueryRepository;
		this.transferTargetResolver = transferTargetResolver;
		this.activityRecorder = activityRecorder;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status') or hasAuthority('report_case:mark_spam')")
	public void handle(ChangeCaseStatusCommand command) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(command.caseId());
		caseAccessPolicy.requireCanViewByUnit(user, caseRow);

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

		caseAccessPolicy.requireCaseStaff(user, caseRow);

		InternalCaseStatus fromStatus = caseRow.internalStatus();
		CaseStatusTransition.validateOrBadRequest(fromStatus, command.toStatus());
		Instant now = Instant.now();
		reportCaseRepository.updateStatus(command.caseId(), command.toStatus(), command.version());
		recordStatusChange(user, command, fromStatus, now);
	}

	private void handleTransferToInvestigation(
			CurrentUser user, ReportCaseRow caseRow, ChangeCaseStatusCommand command) {
		caseAccessPolicy.requireAssignedOfficerForTransfer(user, caseRow);
		if (command.handlingUnitId() == null) {
			throw Errors.badRequest(ReportCaseErrors.ASSIGNED_UNIT_REQUIRED);
		}
		policeUnitRepository.requireActive(command.handlingUnitId());

		boolean allowedTarget = transferTargetResolver.findInvestigationTargets(caseRow).stream()
				.anyMatch(unit -> unit.id().equals(command.handlingUnitId()));
		if (!allowedTarget) {
			throw Errors.badRequest(ReportCaseErrors.INVESTIGATION_TARGET_NOT_ALLOWED);
		}

		if (dispatchQueryRepository.findEligibleInvestigatorShifts(command.handlingUnitId()).isEmpty()) {
			throw Errors.badRequest(ReportCaseErrors.NO_ON_DUTY_INVESTIGATOR_AT_UNIT);
		}

		InternalCaseStatus fromStatus = caseRow.internalStatus();
		CaseStatusTransition.validateOrBadRequest(fromStatus, command.toStatus());

		Instant now = Instant.now();
		reportCaseRepository.transferToInvestigation(
				command.caseId(), command.handlingUnitId(), command.version());
		recordStatusChange(user, command, fromStatus, now);
		activityRecorder.recordInvestigationHandoff(
				command.caseId(), user, command.handlingUnitId(), command.reason(), now);
		postTransferUnitStaffEnqueuer.enqueueAfterCommit(command.caseId());
	}

	private void recordStatusChange(
			CurrentUser user, ChangeCaseStatusCommand command, InternalCaseStatus fromStatus, Instant occurredAt) {
		activityRecorder.recordStatusChangedByOfficer(
				command.caseId(),
				user,
				fromStatus,
				command.toStatus(),
				command.reason(),
				occurredAt);
	}
}
