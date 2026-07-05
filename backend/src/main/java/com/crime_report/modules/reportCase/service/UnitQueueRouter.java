package com.crime_report.modules.reportCase.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.dispatch.docentities.repository.CaseDispatchAuditJdbcRepository;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.reportCase.docEntities.repository.CaseAssignmentJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.QueueReason;
import com.crime_report.modules.reportCase.domain.RouteToUnitQueueCommand;

@Service
public class UnitQueueRouter {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAssignmentJdbcRepository caseAssignmentRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final CaseDispatchAuditJdbcRepository dispatchAuditRepository;
	private final CaseActivityRecorder activityRecorder;
	private final IntakeRoutingPolicy intakeRoutingPolicy;

	public UnitQueueRouter(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAssignmentJdbcRepository caseAssignmentRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			CaseDispatchAuditJdbcRepository dispatchAuditRepository,
			CaseActivityRecorder activityRecorder,
			IntakeRoutingPolicy intakeRoutingPolicy) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseAssignmentRepository = caseAssignmentRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.dispatchAuditRepository = dispatchAuditRepository;
		this.activityRecorder = activityRecorder;
		this.intakeRoutingPolicy = intakeRoutingPolicy;
	}

	@Transactional
	public void route(RouteToUnitQueueCommand command, Instant occurredAt) {
		int updated = reportCaseRepository.routeToUnitQueue(
				command.caseId(),
				command.targetUnitId(),
				command.postRouteStatus(),
				occurredAt);
		if (updated > 0) {
			caseAssignmentRepository.softRemoveAllActive(command.caseId(), occurredAt);
			activityRecorder.recordCaseQueued(
					command.caseId(),
					command.targetUnitId(),
					command.queueReason(),
					occurredAt);
		}
	}

	@Transactional
	public void routeOnCitizenSubmit(UUID caseId) {
		Instant occurredAt = Instant.now();
		var caseRow = reportCaseRepository.findById(caseId).orElse(null);
		if (caseRow == null || caseRow.primaryOfficerId() != null) {
			return;
		}

		var routeDecision = intakeRoutingPolicy.resolve(caseRow);
		if (routeDecision.isEmpty()) {
			if (!dispatchAuditRepository.existsByCaseIdAndReason(
					caseId, DispatchAuditReason.NO_WARD_UNIT.name())) {
				dispatchAuditRepository.insert(
						UUID.randomUUID(),
						caseId,
						null,
						null,
						null,
						DispatchAuditReason.NO_WARD_UNIT.name(),
						null,
						occurredAt);
			}
			return;
		}

		IntakeRoutingPolicy.IntakeRouteDecision decision = routeDecision.get();
		if (decision.auditReason() != null) {
			dispatchAuditRepository.insert(
					UUID.randomUUID(),
					caseId,
					null,
					null,
					decision.targetUnitId(),
					decision.auditReason().name(),
					caseRow.urgencyScore(),
					occurredAt);
		}

		route(new RouteToUnitQueueCommand(
				caseId,
				decision.targetUnitId(),
				QueueReason.CITIZEN_SUBMIT,
				InternalCaseStatus.NEW), occurredAt);
	}

	@Transactional
	public void routeAfterRouting(RouteToUnitQueueCommand command, String wardCode, Instant occurredAt) {
		reportCaseRepository.routeToUnitQueueAfterRouting(
				command.caseId(),
				command.targetUnitId(),
				wardCode,
				command.postRouteStatus(),
				occurredAt);
		caseAssignmentRepository.softRemoveAllActive(command.caseId(), occurredAt);
		activityRecorder.recordCaseQueued(
				command.caseId(),
				command.targetUnitId(),
				command.queueReason(),
				occurredAt);
	}
}
