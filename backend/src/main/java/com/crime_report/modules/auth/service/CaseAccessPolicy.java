package com.crime_report.modules.auth.service;

import com.crime_report.shared.exception.EvidenceErrors;
import com.crime_report.shared.exception.ReportCaseErrors;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.crime_report.modules.anonymity.service.CitizenSubjectLookupKeyResolver;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.reportCase.docEntities.repository.CaseAssignmentJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CitizenCaseLinkJdbcRepository;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.service.CaseRoutingPolicy;
import com.crime_report.shared.exception.Errors;

@Component
public class CaseAccessPolicy {

	private final CitizenCaseLinkJdbcRepository citizenCaseLinkRepository;
	private final CitizenSubjectLookupKeyResolver subjectLookupKeyResolver;
	private final CaseRoutingRequestJdbcRepository routingRequestRepository;
	private final CaseRoutingPolicy routingPolicy;
	private final CaseAssignmentJdbcRepository caseAssignmentRepository;
	private final CommanderStaffPolicy commanderStaffPolicy;

	public CaseAccessPolicy(
			CitizenCaseLinkJdbcRepository citizenCaseLinkRepository,
			CitizenSubjectLookupKeyResolver subjectLookupKeyResolver,
			CaseRoutingRequestJdbcRepository routingRequestRepository,
			CaseRoutingPolicy routingPolicy,
			CaseAssignmentJdbcRepository caseAssignmentRepository,
			CommanderStaffPolicy commanderStaffPolicy) {
		this.citizenCaseLinkRepository = citizenCaseLinkRepository;
		this.subjectLookupKeyResolver = subjectLookupKeyResolver;
		this.routingRequestRepository = routingRequestRepository;
		this.routingPolicy = routingPolicy;
		this.caseAssignmentRepository = caseAssignmentRepository;
		this.commanderStaffPolicy = commanderStaffPolicy;
	}

	public void requireCaseOwner(CurrentUser user, UUID caseId) {
		if (!user.hasRole(RoleCode.CITIZEN)) {
			throw Errors.notFound(ReportCaseErrors.REPORT_CASE_NOT_FOUND);
		}
		var lookupKeys = subjectLookupKeyResolver.resolveAll(user.id());
		if (!citizenCaseLinkRepository.existsByCaseIdAndAnyLookupKey(caseId, lookupKeys)) {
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
		requireCanViewByUnit(user, caseRow);
	}

	/**
	 * Unit queue visibility: handling unit, receiving unit (read-only), geographic jurisdiction, or national scope.
	 */
	public void requireCanViewByUnit(CurrentUser user, ReportCaseRow caseRow) {
		if (user.hasScopeAll()) {
			return;
		}
		if (belongsToUnit(user, caseRow.handlingUnitId())) {
			return;
		}
		if (belongsToUnit(user, caseRow.receivingUnitId())) {
			return;
		}
		if (matchesGeographicJurisdiction(user, caseRow)) {
			return;
		}
		throw Errors.notFound(ReportCaseErrors.REPORT_CASE_NOT_FOUND);
	}

	/**
	 * Mutations require active PRIMARY or SUPPORTING assignment — unit membership alone is not enough.
	 */
	public void requireCaseStaff(CurrentUser user, ReportCaseRow caseRow) {
		if (caseAssignmentRepository.isActiveStaff(caseRow.id(), user.id())) {
			return;
		}
		throw Errors.forbidden(ReportCaseErrors.NOT_ON_CASE_STAFF);
	}

	public void requireAssignedOfficerForTransfer(CurrentUser user, ReportCaseRow caseRow) {
		if (caseRow.primaryOfficerId() == null || !caseRow.primaryOfficerId().equals(user.id())) {
			throw Errors.forbidden(ReportCaseErrors.TRANSFER_NOT_ASSIGNED_OFFICER);
		}
	}

	/** PRIMARY assignee or commander/admin with jurisdiction over the case location. */
	public void requireCanInitiateTransfer(CurrentUser user, ReportCaseRow caseRow) {
		if (caseRow.primaryOfficerId() != null && caseRow.primaryOfficerId().equals(user.id())) {
			return;
		}
		if (user.hasRole(RoleCode.COMMANDER) || user.hasRole(RoleCode.ADMIN)) {
			commanderStaffPolicy.requireCanManageStaff(user, caseRow);
			return;
		}
		throw Errors.forbidden(ReportCaseErrors.TRANSFER_NOT_ASSIGNED_OFFICER);
	}

	/**
	 * @deprecated Use {@link #requireCaseStaff} — unit jurisdiction no longer grants mutate access.
	 */
	public void requireAssignedCase(CurrentUser user, ReportCaseRow caseRow) {
		requireCaseStaff(user, caseRow);
	}

	public static boolean isMemberOfUnit(CurrentUser user, UUID unitId) {
		if (unitId == null) {
			return false;
		}
		return user.jurisdictions().stream().anyMatch(j -> unitId.equals(j.unitId()));
	}

	private static boolean belongsToUnit(CurrentUser user, UUID unitId) {
		return isMemberOfUnit(user, unitId);
	}

	private static boolean matchesGeographicJurisdiction(CurrentUser user, ReportCaseRow caseRow) {
		for (var jurisdiction : user.jurisdictions()) {
			if (JurisdictionMatcher.matches(
					jurisdiction,
					caseRow.provinceCode(),
					caseRow.wardCode())) {
				return true;
			}
		}
		return false;
	}
}
