package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseListFilter;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseSortKey;
import com.crime_report.shared.pagination.PageRequest;
import com.crime_report.shared.pagination.SortDirection;

public record GetInternalReportCasesQuery(
		PageRequest pageRequest,
		InternalReportCaseSortKey sortKey,
		SortDirection sortDirection,
		InternalReportCaseListFilter filter) {
}
