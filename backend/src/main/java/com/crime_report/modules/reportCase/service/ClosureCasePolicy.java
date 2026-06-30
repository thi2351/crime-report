package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ClosureCasePolicy {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAccessPolicy caseAccessPolicy;

	public ClosureCasePolicy(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAccessPolicy caseAccessPolicy) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseAccessPolicy = caseAccessPolicy;
	}

	public ReportCaseRow requireOpenCaseForClosure(CurrentUser user, UUID caseId) {
		var caseRow = reportCaseRepository.requireById(caseId);
		caseAccessPolicy.requireCanViewByUnit(user, caseRow);
		caseAccessPolicy.requireCaseStaff(user, caseRow);
		if (caseRow.internalStatus().isClosedForEvidenceUpload()) {
			throw Errors.badRequest(ReportCaseErrors.CASE_ALREADY_CLOSED);
		}
		return caseRow;
	}

	public ReportCaseRow requireClosedCaseForReopen(CurrentUser user, UUID caseId) {
		var caseRow = reportCaseRepository.requireById(caseId);
		caseAccessPolicy.requireCanViewByUnit(user, caseRow);
		caseAccessPolicy.requireCaseStaff(user, caseRow);
		if (!caseRow.internalStatus().isClosedForEvidenceUpload()) {
			throw Errors.badRequest(ReportCaseErrors.CASE_NOT_CLOSED);
		}
		return caseRow;
	}
}
