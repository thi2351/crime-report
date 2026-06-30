package com.crime_report.modules.reportCase.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.domain.InvestigationTargetScope;
import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;

@Service
public class TransferTargetResolver {

	public record InvestigationTarget(PoliceUnitRow unit, InvestigationTargetScope scope) {
	}

	private final PoliceUnitJdbcRepository policeUnitRepository;

	public TransferTargetResolver(PoliceUnitJdbcRepository policeUnitRepository) {
		this.policeUnitRepository = policeUnitRepository;
	}

	public List<InvestigationTarget> findInvestigationTargetsWithScope(ReportCaseRow caseRow) {
		return mergeTargets(
				caseRow.categoryId(),
				caseRow.provinceCode(),
				caseRow.wardCode());
	}

	public List<InvestigationTarget> findInvestigationTargetsWithScope(UUID categoryId, String provinceCode, String wardCode) {
		return mergeTargets(categoryId, provinceCode, wardCode);
	}

	public List<PoliceUnitRow> findInvestigationTargets(UUID categoryId, String provinceCode) {
		return findInvestigationTargetsWithScope(categoryId, provinceCode, null).stream()
				.map(InvestigationTarget::unit)
				.toList();
	}

	public List<PoliceUnitRow> findInvestigationTargets(ReportCaseRow caseRow) {
		return findInvestigationTargetsWithScope(caseRow).stream()
				.map(InvestigationTarget::unit)
				.toList();
	}

	public boolean isAllowedInvestigationTarget(ReportCaseRow caseRow, UUID targetUnitId) {
		return findInvestigationTargetsWithScope(caseRow).stream()
				.anyMatch(target -> target.unit().id().equals(targetUnitId));
	}

	private List<InvestigationTarget> mergeTargets(UUID categoryId, String provinceCode, String wardCode) {
		Map<UUID, InvestigationTarget> merged = new LinkedHashMap<>();

		if (provinceCode != null && !provinceCode.isBlank() && wardCode != null && !wardCode.isBlank()) {
			policeUnitRepository.findWardGeneralInvestigationOffice(provinceCode, wardCode)
					.ifPresent(unit -> merged.put(unit.id(), new InvestigationTarget(unit, InvestigationTargetScope.WARD_GENERAL)));
		}

		if (categoryId != null && provinceCode != null && !provinceCode.isBlank()) {
			for (PoliceUnitRow unit : policeUnitRepository.listInvestigationUnitsByCategory(categoryId, provinceCode)) {
				merged.putIfAbsent(unit.id(), new InvestigationTarget(unit, InvestigationTargetScope.PROVINCE_SPECIALIZED));
			}
		}

		return new ArrayList<>(merged.values());
	}
}
