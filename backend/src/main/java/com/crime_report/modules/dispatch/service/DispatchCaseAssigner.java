package com.crime_report.modules.dispatch.service;

import com.crime_report.modules.dispatch.docentities.repository.CaseDispatchAuditJdbcRepository;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.dispatch.domain.EligibleDutyShift;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.BiFunction;

@Service
public class DispatchCaseAssigner {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final DispatchQueryRepository dispatchQueryRepository;
	private final CaseDispatchAuditJdbcRepository dispatchAuditRepository;
	private final CaseActivityRecorder activityRecorder;
	private final Random dispatchRandom;

	public DispatchCaseAssigner(
			ReportCaseJdbcRepository reportCaseRepository,
			DispatchQueryRepository dispatchQueryRepository,
			CaseDispatchAuditJdbcRepository dispatchAuditRepository,
			CaseActivityRecorder activityRecorder,
			Random dispatchRandom) {
		this.reportCaseRepository = reportCaseRepository;
		this.dispatchQueryRepository = dispatchQueryRepository;
		this.dispatchAuditRepository = dispatchAuditRepository;
		this.activityRecorder = activityRecorder;
		this.dispatchRandom = dispatchRandom;
	}

	@Transactional
	public void assign(UUID caseId) {
		var caseRow = reportCaseRepository.findById(caseId).orElse(null);
		if (caseRow == null || caseRow.primaryOfficerId() != null) {
			return;
		}

		assignFromCandidates(
				caseId,
				dispatchQueryRepository.findEligibleDutyShifts(caseRow.provinceCode(), caseRow.wardCode()),
				DispatchAuditReason.NO_WARD_ON_DUTY,
				DispatchAuditReason.LOAD_BALANCED,
				(id, shift) -> reportCaseRepository.assignAutoDispatch(id, shift.userId(), shift.unitId()));
	}

	/**
	 * Ward → province escalation: reassign to a province on-duty officer ({@code duty_shifts.ward_code IS NULL}).
	 * Invoked by the escalation workflow when it lands — not on initial citizen submit.
	 */
	@Transactional
	public void assignForProvinceEscalation(UUID caseId) {
		var caseRow = reportCaseRepository.findById(caseId).orElse(null);
		if (caseRow == null) {
			return;
		}

		assignFromCandidates(
				caseId,
				dispatchQueryRepository.findEligibleProvinceDutyShifts(caseRow.provinceCode()),
				DispatchAuditReason.NO_PROVINCE_ON_DUTY,
				DispatchAuditReason.PROVINCE_ESCALATION_LOAD_BALANCED,
				(id, shift) -> reportCaseRepository.assignProvinceEscalation(id, shift.userId(), shift.unitId()));
	}

	private void assignFromCandidates(
			UUID caseId,
			List<EligibleDutyShift> candidates,
			DispatchAuditReason emptyReason,
			DispatchAuditReason successReason,
			BiFunction<UUID, EligibleDutyShift, Integer> assignFn) {
		if (candidates.isEmpty()) {
			dispatchAuditRepository.insert(
					UUID.randomUUID(),
					caseId,
					null,
					null,
					null,
					emptyReason.name(),
					null,
					Instant.now());
			return;
		}

		EligibleDutyShift selected = DispatchLoadBalancer.pickMinimumLoad(candidates, dispatchRandom);
		if (assignFn.apply(caseId, selected) == 0) {
			return;
		}

		Instant now = Instant.now();
		dispatchAuditRepository.insert(
				UUID.randomUUID(),
				caseId,
				selected.shiftId(),
				selected.userId(),
				selected.unitId(),
				successReason.name(),
				selected.openCaseCount(),
				now);
		activityRecorder.recordOfficerAssigned(
				caseId, selected.userId(), selected.unitId(), successReason.name(), now);
	}
}
