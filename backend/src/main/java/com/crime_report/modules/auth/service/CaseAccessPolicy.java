package com.crime_report.modules.auth.service;

import com.crime_report.shared.exception.EvidenceErrors;
import com.crime_report.shared.exception.ReportCaseErrors;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.crime_report.modules.anonymity.service.SubjectLookupKeyDeriver;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.reportCase.docEntities.repository.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CitizenCaseLinkJdbcRepository;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.service.CaseRoutingPolicy;
import com.crime_report.shared.exception.Errors;

@Component
public class CaseAccessPolicy {

	private final CitizenCaseLinkJdbcRepository citizenCaseLinkRepository;
	private final SubjectLookupKeyDeriver subjectLookupKeyDeriver;
	private final CaseRoutingRequestJdbcRepository routingRequestRepository;
	private final CaseRoutingPolicy routingPolicy;

	public CaseAccessPolicy(
			CitizenCaseLinkJdbcRepository citizenCaseLinkRepository,
			SubjectLookupKeyDeriver subjectLookupKeyDeriver,
			CaseRoutingRequestJdbcRepository routingRequestRepository,
			CaseRoutingPolicy routingPolicy) {
		this.citizenCaseLinkRepository = citizenCaseLinkRepository;
		this.subjectLookupKeyDeriver = subjectLookupKeyDeriver;
		this.routingRequestRepository = routingRequestRepository;
		this.routingPolicy = routingPolicy;
	}

	public void requireCaseOwner(CurrentUser user, UUID caseId) {
		if (!user.hasRole(RoleCode.CITIZEN)) {
			throw Errors.notFound(ReportCaseErrors.REPORT_CASE_NOT_FOUND);
		}
		String lookupKey = subjectLookupKeyDeriver.compute(user.id());
		if (!citizenCaseLinkRepository.existsByCaseIdAndLookupKey(caseId, lookupKey)) {
			throw Errors.notFound(ReportCaseErrors.REPORT_CASE_NOT_FOUND);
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
		throw Errors.forbidden(ReportCaseErrors.JURISDICTION_DENIED);
	}

	/**
	 * Gate for streaming evidence file content — citizen owner (visible files only) or internal jurisdiction.
	 */
	public void requireCanViewEvidenceContent(CurrentUser user, ReportCaseRow caseRow, boolean visibleToCitizen) {
		if (user.hasRole(RoleCode.CITIZEN)) {
			if (!visibleToCitizen) {
				throw Errors.notFound(EvidenceErrors.EVIDENCE_NOT_FOUND);
			}
			requireCaseOwner(user, caseRow.id());
			return;
		}
		requireCanViewInternalCase(user, caseRow);
	}

	/**
	 * Gate for internal case detail and evidence download.
	 * While routing is pending, the producer ward keeps normal jurisdiction access; the target unit
	 * may also view the case before acceptance (e.g. ward not updated yet on escalate inbox).
	 */
	public void requireCanViewInternalCase(CurrentUser user, ReportCaseRow caseRow) {
		var pending = routingRequestRepository.findPendingByCaseId(caseRow.id()).orElse(null);
		if (pending != null && routingPolicy.isTargetUnit(user, pending)) {
			return;
		}
		requireJurisdiction(user, caseRow);
	}

	public void requireAssignedOfficerForTransfer(CurrentUser user, ReportCaseRow caseRow) {
		if (caseRow.primaryOfficerId() == null || !caseRow.primaryOfficerId().equals(user.id())) {
			throw Errors.forbidden(ReportCaseErrors.TRANSFER_NOT_ASSIGNED_OFFICER);
		}
	}

	/**
	 * Case is assigned to this officer directly, or to a police unit linked on the officer's jurisdiction.
	 */
	public void requireAssignedCase(CurrentUser user, ReportCaseRow caseRow) {
		if (caseRow.primaryOfficerId() != null && caseRow.primaryOfficerId().equals(user.id())) {
			return;
		}
		UUID handlingUnitId = caseRow.handlingUnitId();
		if (handlingUnitId != null) {
			for (var jurisdiction : user.jurisdictions()) {
				if (handlingUnitId.equals(jurisdiction.unitId())) {
					return;
				}
			}
		}
		throw Errors.notFound(ReportCaseErrors.REPORT_CASE_NOT_FOUND);
	}
}
