package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.ReportCaseErrors;
import com.crime_report.shared.exception.RoutingErrors;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.CaseDispatchAuditJdbcRepository;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CaseAssignmentJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.QueueReason;
import com.crime_report.modules.reportCase.domain.RouteToUnitQueueCommand;
import com.crime_report.modules.reportCase.domain.RoutingRequestStatus;
import com.crime_report.modules.reportCase.domain.UnitType;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.modules.reportCase.service.CaseRoutingPolicy;
import com.crime_report.modules.reportCase.service.UnitQueueRouter;
import com.crime_report.shared.exception.Errors;

@Service
public class AcceptCaseRoutingRequestHandler {

	private final CaseRoutingRequestJdbcRepository routingRequestRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAssignmentJdbcRepository caseAssignmentRepository;
	private final CaseDispatchAuditJdbcRepository dispatchAuditRepository;
	private final DispatchQueryRepository dispatchQueryRepository;
	private final CaseRoutingPolicy routingPolicy;
	private final CurrentUserService currentUserService;
	private final CaseActivityRecorder activityRecorder;
	private final UnitQueueRouter unitQueueRouter;

	public AcceptCaseRoutingRequestHandler(
			CaseRoutingRequestJdbcRepository routingRequestRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAssignmentJdbcRepository caseAssignmentRepository,
			CaseDispatchAuditJdbcRepository dispatchAuditRepository,
			DispatchQueryRepository dispatchQueryRepository,
			CaseRoutingPolicy routingPolicy,
			CurrentUserService currentUserService,
			CaseActivityRecorder activityRecorder,
			UnitQueueRouter unitQueueRouter) {
		this.routingRequestRepository = routingRequestRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.reportCaseRepository = reportCaseRepository;
		this.caseAssignmentRepository = caseAssignmentRepository;
		this.dispatchAuditRepository = dispatchAuditRepository;
		this.dispatchQueryRepository = dispatchQueryRepository;
		this.routingPolicy = routingPolicy;
		this.currentUserService = currentUserService;
		this.activityRecorder = activityRecorder;
		this.unitQueueRouter = unitQueueRouter;
	}

	@Transactional
	public void handle(AcceptCaseRoutingRequestCommand command) {
		var user = currentUserService.requireCurrentUser();
		var request = routingRequestRepository.requireById(command.routingRequestId());
		if (request.status() != RoutingRequestStatus.PENDING) {
			throw Errors.badRequest(RoutingErrors.ROUTING_REQUEST_NOT_PENDING);
		}
		routingPolicy.requireTargetUnit(user, request);

		routingPolicy.requireRoutingAllowed(request);

		var caseRow = reportCaseRepository.requireById(request.caseId());
		UUID receivingUnitIdBeforeAccept = caseRow.receivingUnitId();
		var toUnit = policeUnitRepository.requireById(request.toUnitId());

		if (routingPolicy.isInvestigationHandoff(request.routingType())) {
			if (dispatchQueryRepository.findEligibleInvestigatorShifts(request.toUnitId()).isEmpty()) {
				throw Errors.badRequest(ReportCaseErrors.NO_ON_DUTY_INVESTIGATOR_AT_UNIT);
			}
		}
		else if (routingPolicy.isEscalation(request.routingType())
				&& request.caseStatusBefore() == InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION
				&& toUnit.unitType() == UnitType.INVESTIGATION_OFFICE
				&& dispatchQueryRepository.findEligibleInvestigatorShifts(request.toUnitId()).isEmpty()) {
			throw Errors.badRequest(ReportCaseErrors.NO_ON_DUTY_INVESTIGATOR_AT_UNIT);
		}

		Instant now = Instant.now();
		routingRequestRepository.resolve(
				command.routingRequestId(),
				RoutingRequestStatus.ACCEPTED,
				user.id(),
				now,
				null);

		var statusAfterAccept = routingPolicy.caseStatusAfterAccept(
				request.routingType(), request.caseStatusBefore());

		if (routingPolicy.isInvestigationHandoff(request.routingType())) {
			reportCaseRepository.acceptInvestigationHandoff(request.caseId(), toUnit.id());
			caseAssignmentRepository.softRemoveAllActive(request.caseId(), now);
			activityRecorder.recordInvestigationHandoff(
					request.caseId(), user, toUnit.id(), request.reason(), now);
		}
		else {
			unitQueueRouter.routeAfterRouting(
					new RouteToUnitQueueCommand(
							request.caseId(),
							toUnit.id(),
							QueueReason.ROUTING_ACCEPT,
							statusAfterAccept),
					routingPolicy.wardCodeOnAccept(toUnit, request.routingType()),
					now);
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

		if (!routingPolicy.isInvestigationHandoff(request.routingType())) {
			activityRecorder.recordRoutingAccepted(
					request.caseId(),
					user,
					request.routingType(),
					request.fromUnitId(),
					request.toUnitId(),
					null,
					now);
			activityRecorder.recordUnitTransferred(
					request.caseId(),
					user,
					request.fromUnitId(),
					request.toUnitId(),
					receivingUnitIdBeforeAccept,
					request.reason(),
					now);
		}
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
