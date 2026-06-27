package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.RoutingErrors;

import java.time.Instant;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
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
		requireVerificationClaimPhase(caseRow);
		requireOnDutyAtHandlingUnit(user, caseRow.handlingUnitId());
		CaseStatusTransition.validateOrBadRequest(InternalCaseStatus.NEW, InternalCaseStatus.VERIFYING);

		Instant occurredAt = Instant.now();
		int updated = reportCaseRepository.claimForVerification(
				command.caseId(), user.id(), caseRow.handlingUnitId(), occurredAt);
		if (updated == 0) {
			throwClaimConflict(reportCaseRepository.requireById(command.caseId()));
		}

		caseAssignmentRepository.insertPrimary(command.caseId(), user.id(), user.id(), occurredAt);
		activityRecorder.recordCaseClaimed(command.caseId(), user, occurredAt);
		return detailHandler.handle(command.caseId());
	}

	private static void requireMemberOfHandlingUnit(CurrentUser user, ReportCaseRow caseRow) {
		UUID handlingUnitId = caseRow.handlingUnitId();
		if (handlingUnitId == null) {
			throw Errors.forbidden(RoutingErrors.CLAIM_NOT_IN_HANDLING_UNIT);
		}
		boolean member = user.jurisdictions().stream()
				.map(Jurisdiction::unitId)
				.anyMatch(handlingUnitId::equals);
		if (!member) {
			throw Errors.forbidden(RoutingErrors.CLAIM_NOT_IN_HANDLING_UNIT);
		}
	}

	private static void requireVerificationClaimPhase(ReportCaseRow caseRow) {
		if (caseRow.primaryOfficerId() != null) {
			throw Errors.conflict(RoutingErrors.CASE_ALREADY_CLAIMED);
		}
		if (caseRow.internalStatus() != InternalCaseStatus.NEW) {
			throw Errors.badRequest(RoutingErrors.CLAIM_WRONG_PHASE);
		}
	}

	private void requireOnDutyAtHandlingUnit(CurrentUser user, UUID handlingUnitId) {
		if (!dispatchQueryRepository.isOnDutyDutyOfficerAtUnit(user.id(), handlingUnitId)) {
			throw Errors.forbidden(RoutingErrors.OFF_DUTY_CANNOT_CLAIM);
		}
	}

	private static void throwClaimConflict(ReportCaseRow caseRow) {
		if (caseRow.primaryOfficerId() != null) {
			throw Errors.conflict(RoutingErrors.CASE_ALREADY_CLAIMED);
		}
		if (caseRow.internalStatus() != InternalCaseStatus.NEW) {
			throw Errors.badRequest(RoutingErrors.CLAIM_WRONG_PHASE);
		}
		throw Errors.conflict(RoutingErrors.CASE_ALREADY_CLAIMED);
	}
}
