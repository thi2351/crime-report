package com.crime_report.modules.reportCase.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;

@Service
public class TransferTargetResolver {

	private final PoliceUnitJdbcRepository policeUnitRepository;

	public TransferTargetResolver(PoliceUnitJdbcRepository policeUnitRepository) {
		this.policeUnitRepository = policeUnitRepository;
	}

	public List<PoliceUnitRow> findInvestigationTargets(UUID categoryId, String provinceCode) {
		if (categoryId == null || provinceCode == null || provinceCode.isBlank()) {
			return List.of();
		}
		return policeUnitRepository.listInvestigationUnitsByCategory(categoryId, provinceCode);
	}

	public List<PoliceUnitRow> findInvestigationTargets(ReportCaseRow caseRow) {
		return findInvestigationTargets(caseRow.categoryId(), caseRow.provinceCode());
	}
}
