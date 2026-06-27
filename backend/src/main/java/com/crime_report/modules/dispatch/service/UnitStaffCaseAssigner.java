package com.crime_report.modules.dispatch.service;

import com.crime_report.modules.dispatch.docentities.repository.CaseDispatchAuditJdbcRepository;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.dispatch.domain.EligibleDutyShift;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;

@Service
public class UnitStaffCaseAssigner {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseDispatchAuditJdbcRepository dispatchAuditRepository;
	private final DispatchQueryRepository dispatchQueryRepository;
	private final CaseActivityRecorder activityRecorder;
	private final Random dispatchRandom;

	public UnitStaffCaseAssigner(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseDispatchAuditJdbcRepository dispatchAuditRepository,
			DispatchQueryRepository dispatchQueryRepository,
			CaseActivityRecorder activityRecorder,
			Random dispatchRandom) {
		this.reportCaseRepository = reportCaseRepository;
		this.dispatchAuditRepository = dispatchAuditRepository;
		this.dispatchQueryRepository = dispatchQueryRepository;
		this.activityRecorder = activityRecorder;
		this.dispatchRandom = dispatchRandom;
	}

	@Transactional
	public void assign(UUID caseId) {
		var caseRow = reportCaseRepository.findById(caseId).orElse(null);
		if (caseRow == null
				|| caseRow.assignedUnitId() == null
				|| caseRow.internalStatus() != InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION) {
			return;
		}

		if (caseRow.assignedOfficerId() != null) {
			if (dispatchAuditRepository.existsByCaseIdAndReason(
					caseId, DispatchAuditReason.UNIT_AUTO_STAFFED.name())) {
				return;
			}
			return;
		}

		UUID unitId = caseRow.assignedUnitId();
		List<EligibleDutyShift> candidates = dispatchQueryRepository.findEligibleInvestigatorShifts(unitId);
		if (candidates.isEmpty()) {
			dispatchAuditRepository.insert(
					UUID.randomUUID(),
					caseId,
					null,
					null,
					unitId,
					DispatchAuditReason.NO_ON_DUTY_INVESTIGATOR.name(),
					null,
					Instant.now());
			return;
		}

		EligibleDutyShift selected = pickMinimumLoad(candidates);
		int updated = reportCaseRepository.assignUnitStaff(caseId, selected.userId(), unitId);
		if (updated == 0) {
			return;
		}

		Instant now = Instant.now();
		dispatchAuditRepository.insert(
				UUID.randomUUID(),
				caseId,
				selected.shiftId(),
				selected.userId(),
				unitId,
				DispatchAuditReason.UNIT_AUTO_STAFFED.name(),
				selected.openCaseCount(),
				now);
		activityRecorder.recordOfficerAssigned(
				caseId, selected.userId(), unitId, DispatchAuditReason.UNIT_AUTO_STAFFED.name(), now);
	}

	private EligibleDutyShift pickMinimumLoad(List<EligibleDutyShift> shifts) {
		int minLoad = shifts.stream().mapToInt(EligibleDutyShift::openCaseCount).min().orElseThrow();
		List<EligibleDutyShift> tied = shifts.stream()
				.filter(shift -> shift.openCaseCount() == minLoad)
				.toList();
		return tied.get(dispatchRandom.nextInt(tied.size()));
	}
}
