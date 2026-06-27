package com.crime_report.modules.reportCase.business.command;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.CaseDispatchAuditJdbcRepository;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.dispatch.service.DispatchCaseAssigner;
import com.crime_report.modules.dispatch.service.UnitStaffCaseAssigner;
import com.crime_report.modules.reportCase.docEntities.repository.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.RoutingRequestStatus;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.modules.reportCase.service.CaseRoutingPolicy;
import com.crime_report.shared.exception.Errors;

@Service
public class AcceptCaseRoutingRequestHandler {

	private final CaseRoutingRequestJdbcRepository routingRequestRepository;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final CaseDispatchAuditJdbcRepository dispatchAuditRepository;
	private final DispatchCaseAssigner dispatchCaseAssigner;
	private final UnitStaffCaseAssigner unitStaffCaseAssigner;
	private final DispatchQueryRepository dispatchQueryRepository;
	private final CaseRoutingPolicy routingPolicy;
	private final CurrentUserService currentUserService;
	private final CaseActivityRecorder activityRecorder;

	public AcceptCaseRoutingRequestHandler(
			CaseRoutingRequestJdbcRepository routingRequestRepository,
			ReportCaseJdbcRepository reportCaseRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			CaseDispatchAuditJdbcRepository dispatchAuditRepository,
			DispatchCaseAssigner dispatchCaseAssigner,
			UnitStaffCaseAssigner unitStaffCaseAssigner,
			DispatchQueryRepository dispatchQueryRepository,
			CaseRoutingPolicy routingPolicy,
			CurrentUserService currentUserService,
			CaseActivityRecorder activityRecorder) {
		this.routingRequestRepository = routingRequestRepository;
		this.reportCaseRepository = reportCaseRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.dispatchAuditRepository = dispatchAuditRepository;
		this.dispatchCaseAssigner = dispatchCaseAssigner;
		this.unitStaffCaseAssigner = unitStaffCaseAssigner;
		this.dispatchQueryRepository = dispatchQueryRepository;
		this.routingPolicy = routingPolicy;
		this.currentUserService = currentUserService;
		this.activityRecorder = activityRecorder;
	}

	@Transactional
	public void handle(AcceptCaseRoutingRequestCommand command) {
		var user = currentUserService.requireCurrentUser();
		var request = routingRequestRepository.requireById(command.routingRequestId());
		if (request.status() != RoutingRequestStatus.PENDING) {
			throw Errors.badRequest(Errors.ROUTING_REQUEST_NOT_PENDING);
		}
		routingPolicy.requireTargetUnit(user, request);

		routingPolicy.requireRoutingAllowed(request);

		if (routingPolicy.isEscalation(request.routingType())
				&& request.caseStatusBefore() == InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION
				&& dispatchQueryRepository.findEligibleInvestigatorShifts(request.toUnitId()).isEmpty()) {
			throw Errors.badRequest(Errors.NO_ON_DUTY_INVESTIGATOR_AT_UNIT);
		}

		Instant now = Instant.now();
		routingRequestRepository.resolve(
				command.routingRequestId(),
				RoutingRequestStatus.ACCEPTED,
				user.id(),
				now,
				null);

		var toUnit = policeUnitRepository.requireById(request.toUnitId());
		var statusAfterAccept = routingPolicy.caseStatusAfterAccept(
				request.routingType(), request.caseStatusBefore());
		reportCaseRepository.applyRoutingFromUnit(
				request.caseId(),
				toUnit.id(),
				routingPolicy.wardCodeOnAccept(toUnit, request.routingType()),
				statusAfterAccept);

		if (routingPolicy.isEscalation(request.routingType())) {
			if (request.caseStatusBefore() == InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION) {
				unitStaffCaseAssigner.assign(request.caseId());
			} else {
				dispatchCaseAssigner.assignForProvinceEscalation(request.caseId());
			}
		} else {
			dispatchCaseAssigner.assign(request.caseId());
		}

		dispatchAuditRepository.insert(
				UUID.randomUUID(),
				request.caseId(),
				null,
				null,
				null,
				routingPolicy.acceptAuditReason(request.routingType()),
				null,
				now);

		var updatedCase = reportCaseRepository.requireById(request.caseId());
		activityRecorder.recordRoutingAccepted(
				request.caseId(),
				user,
				request.routingType(),
				request.fromUnitId(),
				request.toUnitId(),
				updatedCase.assignedOfficerId(),
				now);
		if (statusAfterAccept != InternalCaseStatus.WAITING_FOR_TRANSFER) {
			activityRecorder.recordStatusChangedByOfficer(
					request.caseId(),
					user,
					InternalCaseStatus.WAITING_FOR_TRANSFER,
					statusAfterAccept,
					null,
					now);
		}
	}
}
