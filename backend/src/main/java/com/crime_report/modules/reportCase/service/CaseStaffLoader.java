package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.docEntities.repository.CaseAssignmentJdbcRepository;
import com.crime_report.modules.reportCase.webModels.CaseStaffMemberResponse;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class CaseStaffLoader {

	private final CaseAssignmentJdbcRepository caseAssignmentRepository;

	public CaseStaffLoader(CaseAssignmentJdbcRepository caseAssignmentRepository) {
		this.caseAssignmentRepository = caseAssignmentRepository;
	}

	public List<CaseStaffMemberResponse> loadForCase(UUID caseId) {
		return caseAssignmentRepository.findActiveByCaseId(caseId).stream()
				.map(row -> new CaseStaffMemberResponse(
						row.userId(),
						row.username(),
						row.role().name(),
						row.addedByUserId(),
						row.addedByUsername(),
						row.createdAt()))
				.toList();
	}
}
