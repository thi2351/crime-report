package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.dispatch.docentities.repository.CaseDispatchAuditJdbcRepository;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.reportCase.docEntities.repository.CaseAssignmentJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.QueueReason;
import com.crime_report.modules.reportCase.domain.RouteToUnitQueueCommand;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class UnitQueueRouter {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAssignmentJdbcRepository caseAssignmentRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final CaseDispatchAuditJdbcRepository dispatchAuditRepository;
	private final CaseActivityRecorder activityRecorder;

	public UnitQueueRouter(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAssignmentJdbcRepository caseAssignmentRepository,
			PoliceUnitJdbcRepository policeUnitRepository,
			CaseDispatchAuditJdbcRepository dispatchAuditRepository,
			CaseActivityRecorder activityRecorder) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseAssignmentRepository = caseAssignmentRepository;
		this.policeUnitRepository = policeUnitRepository;
		this.dispatchAuditRepository = dispatchAuditRepository;
		this.activityRecorder = activityRecorder;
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

		var wardUnit = policeUnitRepository.findActiveWardGeneralPoliceUnit(
				caseRow.provinceCode(),
				caseRow.wardCode());
		if (wardUnit.isEmpty()) {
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

		route(new RouteToUnitQueueCommand(
				caseId,
				wardUnit.get().id(),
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
