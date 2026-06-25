package com.crime_report.modules.reportCase.business.query;

import java.time.Instant;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.CaseStatusHistoryJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseStatusTransition;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.service.CaseAccessAuditLogger;
import com.crime_report.modules.reportCase.service.CaseEvidenceLoader;
import com.crime_report.modules.reportCase.service.CaseTimelineLoader;
import com.crime_report.modules.reportCase.service.EvidenceSummaryLoader;
import com.crime_report.modules.reportCase.service.ReportCaseResponseMapper;
import com.crime_report.modules.reportCase.webModels.InternalReportCaseDetailResponse;

@Service
public class GetInternalReportCaseDetailQueryHandler {

	private static final String OPEN_REASON = "Opened for verification";

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseStatusHistoryJdbcRepository caseStatusHistoryRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final CaseEvidenceLoader evidenceLoader;
	private final EvidenceSummaryLoader evidenceSummaryLoader;
	private final CaseTimelineLoader caseTimelineLoader;
	private final CaseAccessAuditLogger accessAuditLogger;
	private final ReportCaseResponseMapper responseMapper;

	public GetInternalReportCaseDetailQueryHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseStatusHistoryJdbcRepository caseStatusHistoryRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			CaseEvidenceLoader evidenceLoader,
			EvidenceSummaryLoader evidenceSummaryLoader,
			CaseTimelineLoader caseTimelineLoader,
			CaseAccessAuditLogger accessAuditLogger,
			ReportCaseResponseMapper responseMapper) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseStatusHistoryRepository = caseStatusHistoryRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.evidenceLoader = evidenceLoader;
		this.evidenceSummaryLoader = evidenceSummaryLoader;
		this.caseTimelineLoader = caseTimelineLoader;
		this.accessAuditLogger = accessAuditLogger;
		this.responseMapper = responseMapper;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:read')")
	public InternalReportCaseDetailResponse handle(UUID caseId) {
		var user = currentUserService.requireCurrentUser();
		var detailRow = reportCaseRepository.requireDetailById(caseId);
		var caseRow = detailRow.reportCase();
		caseAccessPolicy.requireCanViewInternalCase(user, caseRow);

		if (beginVerificationIfAssignedOfficerOpensNewCase(user, caseRow)) {
			detailRow = reportCaseRepository.requireDetailById(caseId);
			caseRow = detailRow.reportCase();
		}

		var evidence = evidenceLoader.loadForCase(caseId);
		var evidenceSummary = evidenceSummaryLoader.loadForCaseId(caseId);
		var statusHistory = caseTimelineLoader.loadInternalTimeline(caseRow);

		accessAuditLogger.logInternalDetailAccess(user, caseId, caseRow.caseCode());

		return responseMapper.toInternalDetail(detailRow, evidence, evidenceSummary, statusHistory);
	}

	private boolean beginVerificationIfAssignedOfficerOpensNewCase(CurrentUser user, ReportCaseRow caseRow) {
		if (caseRow.internalStatus() != InternalCaseStatus.NEW) {
			return false;
		}
		if (caseRow.assignedOfficerId() == null || !caseRow.assignedOfficerId().equals(user.id())) {
			return false;
		}

		CaseStatusTransition.validate(InternalCaseStatus.NEW, InternalCaseStatus.VERIFYING);
		reportCaseRepository.updateStatus(caseRow.id(), InternalCaseStatus.VERIFYING, caseRow.version());
		caseStatusHistoryRepository.insert(
				UUID.randomUUID(),
				caseRow.id(),
				InternalCaseStatus.NEW.name(),
				InternalCaseStatus.VERIFYING.name(),
				OPEN_REASON,
				user.id(),
				Instant.now());
		return true;
	}
}
