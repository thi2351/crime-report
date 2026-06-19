package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.reportCase.domain.PublicCaseStatus;
import com.crime_report.shared.pagination.PageRequest;
import com.crime_report.shared.pagination.SortDirection;

public record GetCitizenReportCasesQuery(
		PageRequest pageRequest,
		SortDirection sortDirection,
		PublicCaseStatus publicStatus) {
}
