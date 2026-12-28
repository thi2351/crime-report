package com.crime_report.modules.reportCase.lifecycle;

import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.crime_report.modules.reportCase.lifecycle.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.lifecycle.CaseAccessAuditLogger;
import com.crime_report.modules.reportCase.lifecycle.CaseEvidenceLoader;
import com.crime_report.modules.reportCase.lifecycle.CaseStaffLoader;
import com.crime_report.modules.reportCase.activity.CaseTimelineLoader;
import com.crime_report.modules.reportCase.lifecycle.EvidenceSummaryLoader;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseResponseMapper;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseDetailResponse;

@Service
public class GetInternalReportCaseDetailQueryHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final CaseEvidenceLoader evidenceLoader;
	private final EvidenceSummaryLoader evidenceSummaryLoader;
	private final CaseTimelineLoader caseTimelineLoader;
	private final CaseAccessAuditLogger accessAuditLogger;
	private final ReportCaseResponseMapper responseMapper;
	private final CaseStaffLoader caseStaffLoader;

	public GetInternalReportCaseDetailQueryHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			CaseEvidenceLoader evidenceLoader,
			EvidenceSummaryLoader evidenceSummaryLoader,
			CaseTimelineLoader caseTimelineLoader,
			CaseAccessAuditLogger accessAuditLogger,
			ReportCaseResponseMapper responseMapper,
			CaseStaffLoader caseStaffLoader) {
		this.reportCaseRepository = reportCaseRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.evidenceLoader = evidenceLoader;
		this.evidenceSummaryLoader = evidenceSummaryLoader;
		this.caseTimelineLoader = caseTimelineLoader;
		this.accessAuditLogger = accessAuditLogger;
		this.responseMapper = responseMapper;
		this.caseStaffLoader = caseStaffLoader;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:read')")
	public InternalReportCaseDetailResponse handle(UUID caseId) {
		var user = currentUserService.requireCurrentUser();
		var detailRow = reportCaseRepository.requireDetailById(caseId);
		var caseRow = detailRow.reportCase();
		caseAccessPolicy.requireCanViewInternalCase(user, caseRow);

		var evidence = evidenceLoader.loadForCase(caseId);
		var evidenceSummary = evidenceSummaryLoader.loadForCaseId(caseId);
		var activityLog = caseTimelineLoader.loadInternalActivityLog(caseRow);
		var caseStaff = caseStaffLoader.loadForCase(caseId);

		accessAuditLogger.logInternalDetailAccess(user, caseId, caseRow.caseCode());

		return responseMapper.toInternalDetail(detailRow, evidence, evidenceSummary, activityLog, caseStaff);
	}
}
