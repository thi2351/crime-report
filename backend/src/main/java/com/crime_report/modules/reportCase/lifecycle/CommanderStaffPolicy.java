package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.auth.service.JurisdictionMatcher;
import com.crime_report.shared.exception.ReportCaseErrors;

import org.springframework.stereotype.Component;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseRow;
import com.crime_report.shared.exception.Errors;

@Component
public class CommanderStaffPolicy {

	public void requireCanManageStaff(CurrentUser user, ReportCaseRow caseRow) {
		if (!user.hasRole(RoleCode.COMMANDER) && !user.hasRole(RoleCode.ADMIN)) {
			throw Errors.forbidden(ReportCaseErrors.STAFF_MANAGEMENT_REQUIRES_COMMANDER);
		}
		if (user.hasScopeAll()) {
			return;
		}
		boolean inScope = user.jurisdictions().stream()
				.anyMatch(j -> JurisdictionMatcher.matches(
						j, caseRow.provinceCode(), caseRow.wardCode()));
		if (!inScope) {
			throw Errors.forbidden(ReportCaseErrors.JURISDICTION_DENIED);
		}
	}
}
