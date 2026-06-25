package com.crime_report.modules.dispatch.service;

import com.crime_report.modules.dispatch.docentities.repository.CaseDispatchAuditJdbcRepository;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.dispatch.domain.EligibleDutyShift;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;

@Service
public class UnitStaffCaseAssigner {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final DispatchQueryRepository dispatchQueryRepository;
	private final CaseDispatchAuditJdbcRepository dispatchAuditRepository;
	private final Random dispatchRandom;

	public UnitStaffCaseAssigner(
			ReportCaseJdbcRepository reportCaseRepository,
			DispatchQueryRepository dispatchQueryRepository,
			CaseDispatchAuditJdbcRepository dispatchAuditRepository,
			Random dispatchRandom) {
		this.reportCaseRepository = reportCaseRepository;
		this.dispatchQueryRepository = dispatchQueryRepository;
		this.dispatchAuditRepository = dispatchAuditRepository;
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
		String deskType = reportCaseRepository.findCategoryCodeByCaseId(caseId).orElse(null);
		List<EligibleDutyShift> candidates = findInvestigatorPool(unitId, deskType);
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

		dispatchAuditRepository.insert(
				UUID.randomUUID(),
				caseId,
				selected.shiftId(),
				selected.userId(),
				unitId,
				DispatchAuditReason.UNIT_AUTO_STAFFED.name(),
				selected.openCaseCount(),
				Instant.now());
	}

	private List<EligibleDutyShift> findInvestigatorPool(UUID unitId, String deskType) {
		if (deskType != null) {
			List<EligibleDutyShift> deskMatched = dispatchQueryRepository.findEligibleInvestigatorShifts(
					unitId, deskType);
			if (!deskMatched.isEmpty()) {
				return deskMatched;
			}
		}
		return dispatchQueryRepository.findEligibleInvestigatorShifts(unitId, null);
	}

	private EligibleDutyShift pickMinimumLoad(List<EligibleDutyShift> shifts) {
		int minLoad = shifts.stream().mapToInt(EligibleDutyShift::openCaseCount).min().orElseThrow();
		List<EligibleDutyShift> tied = shifts.stream()
				.filter(shift -> shift.openCaseCount() == minLoad)
				.toList();
		return tied.get(dispatchRandom.nextInt(tied.size()));
	}
}
