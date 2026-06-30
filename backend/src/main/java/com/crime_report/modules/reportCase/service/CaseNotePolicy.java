package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class CaseNotePolicy {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAccessPolicy caseAccessPolicy;

	public CaseNotePolicy(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAccessPolicy caseAccessPolicy) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseAccessPolicy = caseAccessPolicy;
	}

	public ReportCaseRow requireReadCase(CurrentUser user, UUID caseId) {
		var caseRow = reportCaseRepository.requireById(caseId);
		caseAccessPolicy.requireCanViewInternalCase(user, caseRow);
		return caseRow;
	}

	public ReportCaseRow requireMutateCase(CurrentUser user, UUID caseId) {
		var caseRow = reportCaseRepository.requireById(caseId);
		caseAccessPolicy.requireCanViewInternalCase(user, caseRow);
		caseAccessPolicy.requireCaseStaff(user, caseRow);
		requireOpenCase(caseRow);
		return caseRow;
	}

	private static void requireOpenCase(ReportCaseRow caseRow) {
		if (caseRow.internalStatus().isClosedForEvidenceUpload()) {
			throw Errors.badRequest(ReportCaseErrors.CASE_CLOSED_FOR_NOTES);
		}
	}
}
