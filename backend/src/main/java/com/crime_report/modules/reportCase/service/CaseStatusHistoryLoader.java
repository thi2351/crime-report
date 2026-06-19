package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.docEntities.repository.CaseStatusHistoryJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseStatusHistoryRow;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class CaseStatusHistoryLoader {

	private final CaseStatusHistoryJdbcRepository historyRepository;

	public CaseStatusHistoryLoader(CaseStatusHistoryJdbcRepository historyRepository) {
		this.historyRepository = historyRepository;
	}

	public List<CaseStatusHistoryRow> loadByCaseId(UUID caseId) {
		return historyRepository.findByCaseIdOrderByChangedAtAsc(caseId);
	}
}
