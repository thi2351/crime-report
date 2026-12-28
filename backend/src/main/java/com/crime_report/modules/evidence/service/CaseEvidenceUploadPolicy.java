package com.crime_report.modules.evidence.service;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.reportCase.lifecycle.CaseAccessPolicy;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseRow;
import com.crime_report.shared.exception.Errors;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class CaseEvidenceUploadPolicy {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAccessPolicy caseAccessPolicy;

	public CaseEvidenceUploadPolicy(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAccessPolicy caseAccessPolicy) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseAccessPolicy = caseAccessPolicy;
	}

	public ReportCaseRow requireCitizenUploadCase(CurrentUser user, UUID caseId) {
		caseAccessPolicy.requireCaseOwner(user, caseId);
		return requireOpenCase(caseId);
	}

	public ReportCaseRow requireCitizenUploadCase(CurrentUser user, String caseCode) {
		var caseRow = reportCaseRepository.requireByCaseCode(caseCode);
		caseAccessPolicy.requireCaseOwner(user, caseRow.id());
		return requireOpenCase(caseRow);
	}

	public ReportCaseRow requireInternalUploadCase(CurrentUser user, UUID caseId) {
		var caseRow = reportCaseRepository.requireById(caseId);
		if (!user.hasRole(RoleCode.DUTY_OFFICER) && !user.hasRole(RoleCode.INVESTIGATOR)) {
			throw Errors.forbidden(EvidenceErrors.EVIDENCE_UPLOAD_NOT_ALLOWED);
		}
		caseAccessPolicy.requireCanViewByUnit(user, caseRow);
		caseAccessPolicy.requireCaseStaff(user, caseRow);
		requireOpenCase(caseRow);
		requireStaffUploadPhase(caseRow);
		return caseRow;
	}

	private static void requireStaffUploadPhase(ReportCaseRow caseRow) {
		InternalCaseStatus status = caseRow.internalStatus();
		if (status != InternalCaseStatus.VERIFYING
				&& status != InternalCaseStatus.WAITING_FOR_TRANSFER
				&& status != InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION) {
			throw Errors.badRequest(EvidenceErrors.CASE_NOT_IN_EVIDENCE_UPLOAD_PHASE);
		}
	}

	public void requireInitiator(CurrentUser user, UUID uploadedByUserId) {
		if (uploadedByUserId == null || !uploadedByUserId.equals(user.id())) {
			throw Errors.forbidden(EvidenceErrors.EVIDENCE_UPLOAD_USER_MISMATCH);
		}
	}

	private ReportCaseRow requireOpenCase(UUID caseId) {
		var caseRow = reportCaseRepository.requireById(caseId);
		return requireOpenCase(caseRow);
	}

	private static ReportCaseRow requireOpenCase(ReportCaseRow caseRow) {
		if (caseRow.internalStatus().isClosedForEvidenceUpload()) {
			throw Errors.badRequest(EvidenceErrors.CASE_CLOSED_FOR_EVIDENCE);
		}
		return caseRow;
	}
}
