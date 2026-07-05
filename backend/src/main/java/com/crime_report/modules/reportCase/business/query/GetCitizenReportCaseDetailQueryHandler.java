package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.CaseClosureResultJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.webModels.ClosureResultResponse;
import com.crime_report.modules.reportCase.service.CaseEvidenceLoader;
import com.crime_report.modules.reportCase.service.CaseTimelineLoader;
import com.crime_report.modules.reportCase.service.EvidenceSummaryLoader;
import com.crime_report.modules.reportCase.service.ReportCaseResponseMapper;
import com.crime_report.modules.reportCase.webModels.CitizenReportCaseDetailResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetCitizenReportCaseDetailQueryHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final CaseEvidenceLoader evidenceLoader;
	private final EvidenceSummaryLoader evidenceSummaryLoader;
	private final CaseTimelineLoader caseTimelineLoader;
	private final ReportCaseResponseMapper responseMapper;
	private final CaseClosureResultJdbcRepository closureResultRepository;

	public GetCitizenReportCaseDetailQueryHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			CaseEvidenceLoader evidenceLoader,
			EvidenceSummaryLoader evidenceSummaryLoader,
			CaseTimelineLoader caseTimelineLoader,
			ReportCaseResponseMapper responseMapper,
			CaseClosureResultJdbcRepository closureResultRepository) {
		this.reportCaseRepository = reportCaseRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.evidenceLoader = evidenceLoader;
		this.evidenceSummaryLoader = evidenceSummaryLoader;
		this.caseTimelineLoader = caseTimelineLoader;
		this.responseMapper = responseMapper;
		this.closureResultRepository = closureResultRepository;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('report_case:read_own')")
	public CitizenReportCaseDetailResponse handle(String caseCode) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireByCaseCode(caseCode);
		caseAccessPolicy.requireCaseOwner(user, caseRow.id());
		var evidence = evidenceLoader.loadVisibleToCitizenForCase(caseRow.id());
		var evidenceSummary = evidenceSummaryLoader.loadForCaseId(caseRow.id());
		var timeline = caseTimelineLoader.loadPublicTimeline(caseRow);
		ClosureResultResponse closureResult = null;
		if (caseRow.internalStatus().isClosedForEvidenceUpload()) {
			closureResult = closureResultRepository.findActiveByCaseId(caseRow.id())
					.map(responseMapper::toClosureResult)
					.orElse(null);
		}
		return responseMapper.toCitizenDetail(caseRow, evidence, evidenceSummary, timeline, closureResult);
	}
}
