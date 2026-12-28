package com.crime_report.modules.reportCase.routing;

import com.crime_report.shared.exception.RoutingErrors;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.CaseDispatchAuditJdbcRepository;
import com.crime_report.modules.reportCase.routing.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.reportCase.unit.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.QueueReason;
import com.crime_report.modules.reportCase.lifecycle.RouteToUnitQueueCommand;
import com.crime_report.modules.reportCase.routing.RoutingRequestStatus;
import com.crime_report.modules.reportCase.activity.CaseActivityRecorder;
import com.crime_report.modules.reportCase.routing.CaseRoutingPolicy;
import com.crime_report.modules.reportCase.lifecycle.UnitQueueRouter;
import com.crime_report.shared.exception.Errors;

@Service
public class RejectCaseRoutingRequestHandler {

	private final CaseRoutingRequestJdbcRepository routingRequestRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseDispatchAuditJdbcRepository dispatchAuditRepository;
	private final CaseRoutingPolicy routingPolicy;
	private final CurrentUserService currentUserService;
	private final CaseActivityRecorder activityRecorder;
	private final UnitQueueRouter unitQueueRouter;

	public RejectCaseRoutingRequestHandler(
			CaseRoutingRequestJdbcRepository routingRequestRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			ReportCaseJdbcRepository reportCaseRepository,
			CaseDispatchAuditJdbcRepository dispatchAuditRepository,
			CaseRoutingPolicy routingPolicy,
			CurrentUserService currentUserService,
			CaseActivityRecorder activityRecorder,
			UnitQueueRouter unitQueueRouter) {
		this.routingRequestRepository = routingRequestRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.reportCaseRepository = reportCaseRepository;
		this.dispatchAuditRepository = dispatchAuditRepository;
		this.routingPolicy = routingPolicy;
		this.currentUserService = currentUserService;
		this.activityRecorder = activityRecorder;
		this.unitQueueRouter = unitQueueRouter;
	}

	@Transactional
	public void handle(RejectCaseRoutingRequestCommand command) {
		var user = currentUserService.requireCurrentUser();
		var request = routingRequestRepository.requireById(command.routingRequestId());
		if (request.status() != RoutingRequestStatus.PENDING) {
			throw Errors.badRequest(RoutingErrors.ROUTING_REQUEST_NOT_PENDING);
		}
		routingPolicy.requireTargetUnit(user, request);

		routingPolicy.requireRoutingAllowed(request);

		Instant now = Instant.now();
		routingRequestRepository.resolve(
				command.routingRequestId(),
				RoutingRequestStatus.REJECTED,
				user.id(),
				now,
				command.reason());

		var fromUnit = policeUnitRepository.requireById(request.fromUnitId());
		if (routingPolicy.isInvestigationHandoff(request.routingType())) {
			reportCaseRepository.restoreAfterInvestigationHandoffReject(
					request.caseId(), fromUnit.id(), request.caseStatusBefore());
		}
		else {
			unitQueueRouter.routeAfterRouting(
					new RouteToUnitQueueCommand(
							request.caseId(),
							fromUnit.id(),
							QueueReason.ROUTING_REJECT_RETURN,
							request.caseStatusBefore()),
					fromUnit.wardCode(),
					now);
		}

		dispatchAuditRepository.insert(
				UUID.randomUUID(),
				request.caseId(),
				null,
				routingPolicy.rejectAuditReason(request.routingType()),
				now);

		activityRecorder.recordRoutingRejected(
				request.caseId(),
				user,
				request.routingType(),
				request.fromUnitId(),
				request.toUnitId(),
				command.reason(),
				now);
		activityRecorder.recordStatusChangedByOfficer(
				request.caseId(),
				user,
				InternalCaseStatus.WAITING_FOR_TRANSFER,
				request.caseStatusBefore(),
				command.reason(),
				now);
	}
}
