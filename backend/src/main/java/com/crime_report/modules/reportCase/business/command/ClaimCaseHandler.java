package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.RoutingErrors;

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
import com.crime_report.modules.reportCase.business.query.GetInternalReportCaseDetailQueryHandler;
import com.crime_report.modules.reportCase.docEntities.repository.CaseAssignmentJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseStatusTransition;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.modules.reportCase.webModels.InternalReportCaseDetailResponse;
import com.crime_report.shared.exception.Errors;

@Service
public class ClaimCaseHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAssignmentJdbcRepository caseAssignmentRepository;
	private final DispatchQueryRepository dispatchQueryRepository;
	private final CurrentUserService currentUserService;
	private final CaseActivityRecorder activityRecorder;
	private final GetInternalReportCaseDetailQueryHandler detailHandler;

	public ClaimCaseHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAssignmentJdbcRepository caseAssignmentRepository,
			DispatchQueryRepository dispatchQueryRepository,
			CurrentUserService currentUserService,
			CaseActivityRecorder activityRecorder,
			GetInternalReportCaseDetailQueryHandler detailHandler) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseAssignmentRepository = caseAssignmentRepository;
		this.dispatchQueryRepository = dispatchQueryRepository;
		this.currentUserService = currentUserService;
		this.activityRecorder = activityRecorder;
		this.detailHandler = detailHandler;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status')")
	public InternalReportCaseDetailResponse handle(ClaimCaseCommand command) {
		CurrentUser user = currentUserService.requireCurrentUser();
		ReportCaseRow caseRow = reportCaseRepository.requireById(command.caseId());

		requireMemberOfHandlingUnit(user, caseRow);

		return switch (caseRow.internalStatus()) {
			case NEW -> claimForVerification(user, command, caseRow);
			case TRANSFERRED_TO_INVESTIGATION -> claimForInvestigation(user, command, caseRow);
			default -> {
				assertUnassigned(caseRow);
				throw Errors.badRequest(RoutingErrors.CLAIM_WRONG_PHASE);
			}
		};
	}

	private InternalReportCaseDetailResponse claimForVerification(
			CurrentUser user, ClaimCaseCommand command, ReportCaseRow caseRow) {
		assertUnassigned(caseRow);
		requireOnDutyForRole(user, caseRow.handlingUnitId(), "DUTY_OFFICER");
		CaseStatusTransition.validateOrBadRequest(InternalCaseStatus.NEW, InternalCaseStatus.VERIFYING);

		Instant occurredAt = Instant.now();
		int updated = reportCaseRepository.claimUnassignedCase(
				command.caseId(),
				user.id(),
				caseRow.handlingUnitId(),
				occurredAt,
				InternalCaseStatus.NEW,
				InternalCaseStatus.VERIFYING);
		if (updated == 0) {
			rethrowClaimConflict(command.caseId());
		}
		return completeClaim(user, caseRow, InternalCaseStatus.VERIFYING, occurredAt);
	}

	private InternalReportCaseDetailResponse claimForInvestigation(
			CurrentUser user, ClaimCaseCommand command, ReportCaseRow caseRow) {
		assertUnassigned(caseRow);
		requireOnDutyForRole(user, caseRow.handlingUnitId(), "INVESTIGATOR");

		Instant occurredAt = Instant.now();
		int updated = reportCaseRepository.claimUnassignedCase(
				command.caseId(),
				user.id(),
				caseRow.handlingUnitId(),
				occurredAt,
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
				null);
		if (updated == 0) {
			rethrowClaimConflict(command.caseId());
		}
		return completeClaim(user, caseRow, caseRow.internalStatus(), occurredAt);
	}

	private InternalReportCaseDetailResponse completeClaim(
			CurrentUser user, ReportCaseRow caseRow, InternalCaseStatus statusAfter, Instant occurredAt) {
		UUID caseId = caseRow.id();
		caseAssignmentRepository.insertPrimary(caseId, user.id(), user.id(), occurredAt);
		activityRecorder.recordCaseClaimed(
				caseId, user, caseRow.handlingUnitId(), caseRow.internalStatus(), statusAfter, occurredAt);
		return detailHandler.handle(caseId);
	}

	private void rethrowClaimConflict(UUID caseId) {
		ReportCaseRow refreshed = reportCaseRepository.requireById(caseId);
		if (refreshed.primaryOfficerId() != null) {
			throw Errors.conflict(RoutingErrors.CASE_ALREADY_CLAIMED);
		}
		throw Errors.badRequest(RoutingErrors.CLAIM_WRONG_PHASE);
	}

	private static void requireMemberOfHandlingUnit(CurrentUser user, ReportCaseRow caseRow) {
		UUID handlingUnitId = caseRow.handlingUnitId();
		if (handlingUnitId == null || !CaseAccessPolicy.isMemberOfUnit(user, handlingUnitId)) {
			throw Errors.forbidden(RoutingErrors.CLAIM_NOT_IN_HANDLING_UNIT);
		}
	}

	private static void assertUnassigned(ReportCaseRow caseRow) {
		if (caseRow.primaryOfficerId() != null) {
			throw Errors.conflict(RoutingErrors.CASE_ALREADY_CLAIMED);
		}
	}

	private void requireOnDutyForRole(CurrentUser user, UUID handlingUnitId, String roleOnDuty) {
		if (user.hasRole(RoleCode.COMMANDER) || user.hasRole(RoleCode.ADMIN)) {
			return;
		}
		if (!dispatchQueryRepository.isOnDutyRoleAtUnit(user.id(), handlingUnitId, roleOnDuty)) {
			throw Errors.forbidden(RoutingErrors.OFF_DUTY_CANNOT_CLAIM);
		}
	}
}
