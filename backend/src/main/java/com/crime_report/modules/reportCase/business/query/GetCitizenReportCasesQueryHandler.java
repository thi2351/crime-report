package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.anonymity.service.CitizenSubjectLookupKeyResolver;
import com.crime_report.modules.reportCase.domain.ReportCaseWithCategoryRow;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.service.EvidenceSummaryLoader;
import com.crime_report.modules.reportCase.service.ReportCaseResponseMapper;
import com.crime_report.modules.reportCase.webModels.CitizenReportCaseSummaryResponse;
import com.crime_report.modules.reportCase.webModels.EvidenceSummaryResponse;
import com.crime_report.shared.pagination.PageResponse;
import com.crime_report.shared.pagination.Pagination;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class GetCitizenReportCasesQueryHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CurrentUserService currentUserService;
	private final CitizenSubjectLookupKeyResolver subjectLookupKeyResolver;
	private final EvidenceSummaryLoader evidenceSummaryLoader;
	private final ReportCaseResponseMapper responseMapper;

	public GetCitizenReportCasesQueryHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CurrentUserService currentUserService,
			CitizenSubjectLookupKeyResolver subjectLookupKeyResolver,
			EvidenceSummaryLoader evidenceSummaryLoader,
			ReportCaseResponseMapper responseMapper) {
		this.reportCaseRepository = reportCaseRepository;
		this.currentUserService = currentUserService;
		this.subjectLookupKeyResolver = subjectLookupKeyResolver;
		this.evidenceSummaryLoader = evidenceSummaryLoader;
		this.responseMapper = responseMapper;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('report_case:read_own')")
	public PageResponse<CitizenReportCaseSummaryResponse> handle(GetCitizenReportCasesQuery query) {
		var user = currentUserService.requireCurrentUser();
		var lookupKeys = subjectLookupKeyResolver.resolveAll(user.id());

		PageResponse<ReportCaseWithCategoryRow> page = Pagination.query(
				query.pageRequest(),
				() -> reportCaseRepository.countBySubjectLookupKeys(lookupKeys, query.publicStatus()),
				(offset, limit) -> reportCaseRepository.findBySubjectLookupKeys(
						lookupKeys,
						query.publicStatus(),
						query.sortDirection(),
						offset,
						limit));

		List<UUID> caseIds = page.content().stream().map(ReportCaseWithCategoryRow::id).toList();
		Map<UUID, EvidenceSummaryResponse> evidenceSummaries = evidenceSummaryLoader.loadForCaseIds(caseIds);

		List<CitizenReportCaseSummaryResponse> content = page.content().stream()
				.map(row -> responseMapper.toCitizenSummary(
						row,
						evidenceSummaries.getOrDefault(row.id(), EvidenceSummaryLoader.EMPTY)))
				.toList();

		return PageResponse.of(content, query.pageRequest(), page.totalElements());
	}
}
