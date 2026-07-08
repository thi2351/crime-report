package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.reportCase.domain.InternalReportCaseListFilter;
import com.crime_report.modules.reportCase.domain.InternalReportCaseSortKey;
import com.crime_report.shared.pagination.PageRequest;
import com.crime_report.shared.pagination.SortDirection;

public record GetInternalReportCasesQuery(
		PageRequest pageRequest,
		InternalReportCaseSortKey sortKey,
		SortDirection sortDirection,
		InternalReportCaseListFilter filter) {
}
