package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.service.ReportCaseResponseMapper;
import com.crime_report.modules.reportCase.webModels.InternalReportCaseSummaryResponse;
import com.crime_report.shared.pagination.PageResponse;
import com.crime_report.shared.pagination.Pagination;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetInternalReportCasesQueryHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CurrentUserService currentUserService;
	private final ReportCaseResponseMapper responseMapper;

	public GetInternalReportCasesQueryHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CurrentUserService currentUserService,
			ReportCaseResponseMapper responseMapper) {
		this.reportCaseRepository = reportCaseRepository;
		this.currentUserService = currentUserService;
		this.responseMapper = responseMapper;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('report_case:read')")
	public PageResponse<InternalReportCaseSummaryResponse> handle(GetInternalReportCasesQuery query) {
		var user = currentUserService.requireCurrentUser();

		var page = Pagination.query(
				query.pageRequest(),
				() -> reportCaseRepository.countForOfficer(user, query.filter()),
				(offset, limit) -> reportCaseRepository.findForOfficer(
						user,
						query.filter(),
						query.sortKey(),
						query.sortDirection(),
						offset,
						limit));

		var content = page.content().stream()
				.map(responseMapper::toInternalSummary)
				.toList();

		return PageResponse.of(content, query.pageRequest(), page.totalElements());
	}
}
