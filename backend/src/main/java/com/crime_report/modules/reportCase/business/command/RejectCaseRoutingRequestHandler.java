package com.crime_report.modules.reportCase.business.command;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.CaseDispatchAuditJdbcRepository;
import com.crime_report.modules.dispatch.service.DispatchCaseAssigner;
import com.crime_report.modules.reportCase.docEntities.repository.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.RoutingRequestStatus;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.modules.reportCase.service.CaseRoutingPolicy;
import com.crime_report.shared.exception.Errors;

@Service
public class RejectCaseRoutingRequestHandler {

	private final CaseRoutingRequestJdbcRepository routingRequestRepository;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final CaseDispatchAuditJdbcRepository dispatchAuditRepository;
	private final DispatchCaseAssigner dispatchCaseAssigner;
	private final CaseRoutingPolicy routingPolicy;
	private final CurrentUserService currentUserService;
	private final CaseActivityRecorder activityRecorder;

	public RejectCaseRoutingRequestHandler(
			CaseRoutingRequestJdbcRepository routingRequestRepository,
			ReportCaseJdbcRepository reportCaseRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			CaseDispatchAuditJdbcRepository dispatchAuditRepository,
			DispatchCaseAssigner dispatchCaseAssigner,
			CaseRoutingPolicy routingPolicy,
			CurrentUserService currentUserService,
			CaseActivityRecorder activityRecorder) {
		this.routingRequestRepository = routingRequestRepository;
		this.reportCaseRepository = reportCaseRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.dispatchAuditRepository = dispatchAuditRepository;
		this.dispatchCaseAssigner = dispatchCaseAssigner;
		this.routingPolicy = routingPolicy;
		this.currentUserService = currentUserService;
		this.activityRecorder = activityRecorder;
	}

	@Transactional
	public void handle(RejectCaseRoutingRequestCommand command) {
		var user = currentUserService.requireCurrentUser();
		var request = routingRequestRepository.requireById(command.routingRequestId());
		if (request.status() != RoutingRequestStatus.PENDING) {
			throw Errors.badRequest(Errors.ROUTING_REQUEST_NOT_PENDING);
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
		reportCaseRepository.applyRoutingFromUnit(
				request.caseId(), fromUnit.id(), fromUnit.wardCode(), request.caseStatusBefore());
		dispatchCaseAssigner.assign(request.caseId());

		dispatchAuditRepository.insert(
				UUID.randomUUID(),
				request.caseId(),
				null,
				null,
				null,
				routingPolicy.rejectAuditReason(request.routingType()),
				null,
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
