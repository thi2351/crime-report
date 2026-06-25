package com.crime_report.modules.auth.service;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.crime_report.modules.anonymity.service.SubjectLookupKeyDeriver;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.reportCase.docEntities.repository.CitizenCaseLinkJdbcRepository;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.shared.exception.Errors;

@Component
public class CaseAccessPolicy {

	private final CitizenCaseLinkJdbcRepository citizenCaseLinkRepository;
	private final SubjectLookupKeyDeriver subjectLookupKeyDeriver;

	public CaseAccessPolicy(
			CitizenCaseLinkJdbcRepository citizenCaseLinkRepository,
			SubjectLookupKeyDeriver subjectLookupKeyDeriver) {
		this.citizenCaseLinkRepository = citizenCaseLinkRepository;
		this.subjectLookupKeyDeriver = subjectLookupKeyDeriver;
	}

	public void requireCaseOwner(CurrentUser user, UUID caseId) {
		if (!user.hasRole(RoleCode.CITIZEN)) {
			throw Errors.notFound(Errors.REPORT_CASE_NOT_FOUND);
		}
		String lookupKey = subjectLookupKeyDeriver.compute(user.id());
		if (!citizenCaseLinkRepository.existsByCaseIdAndLookupKey(caseId, lookupKey)) {
			throw Errors.notFound(Errors.REPORT_CASE_NOT_FOUND);
		}
	}

	public void requireJurisdiction(CurrentUser user, ReportCaseRow caseRow) {
		if (user.hasScopeAll()) {
			return;
		}
		for (var jurisdiction : user.jurisdictions()) {
			if (JurisdictionMatcher.matches(
					jurisdiction,
					caseRow.provinceCode(),
					caseRow.wardCode())) {
				return;
			}
		}
		throw Errors.forbidden(Errors.JURISDICTION_DENIED);
	}

	/**
	 * Gate for streaming evidence file content — citizen owner (visible files only) or internal jurisdiction.
	 */
	public void requireCanViewEvidenceContent(CurrentUser user, ReportCaseRow caseRow, boolean visibleToCitizen) {
		if (user.hasRole(RoleCode.CITIZEN)) {
			if (!visibleToCitizen) {
				throw Errors.notFound(Errors.EVIDENCE_NOT_FOUND);
			}
			requireCaseOwner(user, caseRow.id());
			return;
		}
		requireCanViewInternalCase(user, caseRow);
	}

	/**
	 * Gate for internal case detail and evidence download — same jurisdiction rule as {@link #requireJurisdiction}.
	 */
	public void requireCanViewInternalCase(CurrentUser user, ReportCaseRow caseRow) {
		requireJurisdiction(user, caseRow);
	}

	public void requireAssignedOfficerForTransfer(CurrentUser user, ReportCaseRow caseRow) {
		if (caseRow.assignedOfficerId() == null || !caseRow.assignedOfficerId().equals(user.id())) {
			throw Errors.forbidden(Errors.TRANSFER_NOT_ASSIGNED_OFFICER);
		}
	}

	/**
	 * Case is assigned to this officer directly, or to a police unit linked on the officer's jurisdiction.
	 */
	public void requireAssignedCase(CurrentUser user, ReportCaseRow caseRow) {
		if (caseRow.assignedOfficerId() != null && caseRow.assignedOfficerId().equals(user.id())) {
			return;
		}
		UUID assignedUnitId = caseRow.assignedUnitId();
		if (assignedUnitId != null) {
			for (var jurisdiction : user.jurisdictions()) {
				if (assignedUnitId.equals(jurisdiction.unitId())) {
					return;
				}
			}
		}
		throw Errors.notFound(Errors.REPORT_CASE_NOT_FOUND);
	}
}
