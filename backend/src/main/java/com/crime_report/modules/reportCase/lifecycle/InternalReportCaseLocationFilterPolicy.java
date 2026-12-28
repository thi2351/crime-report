package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.shared.exception.ReportCaseErrors;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.domain.ScopeLevel;
import com.crime_report.modules.auth.service.JurisdictionMatcher;
import com.crime_report.modules.location.docentities.repository.LocationJdbcRepository;
import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import org.springframework.stereotype.Component;

@Component
public class InternalReportCaseLocationFilterPolicy {

	private final LocationJdbcRepository locationRepository;

	public InternalReportCaseLocationFilterPolicy(LocationJdbcRepository locationRepository) {
		this.locationRepository = locationRepository;
	}

	public record ValidatedLocationFilter(String provinceCode, String wardCode) {
	}

	public ValidatedLocationFilter validateAndNormalize(CurrentUser user, String provinceCode, String wardCode) {
		if (provinceCode == null || provinceCode.isBlank()) {
			if (wardCode != null && !wardCode.isBlank()) {
				throw Errors.badRequest(new ErrorItem(
						"provinceCode", "required", "Province code is required when filtering by ward"));
			}
			return new ValidatedLocationFilter(null, null);
		}

		String normalizedProvince = provinceCode.trim();
		locationRepository.findProvinceByCode(normalizedProvince)
				.orElseThrow(() -> Errors.badRequest(ReportCaseErrors.UNKNOWN_PROVINCE_CODE));

		String normalizedWard = null;
		if (wardCode != null && !wardCode.isBlank()) {
			normalizedWard = wardCode.trim();
			locationRepository.findWardByCodeInProvince(normalizedWard, normalizedProvince)
					.orElseThrow(() -> Errors.badRequest(ReportCaseErrors.UNKNOWN_WARD_CODE));
		}

		requireWithinJurisdiction(user, normalizedProvince, normalizedWard);
		return new ValidatedLocationFilter(normalizedProvince, normalizedWard);
	}

	private static void requireWithinJurisdiction(CurrentUser user, String provinceCode, String wardCode) {
		if (user.hasScopeAll()) {
			return;
		}
		if (user.jurisdictions().isEmpty()) {
			throw Errors.forbidden(ReportCaseErrors.JURISDICTION_DENIED);
		}
		boolean allowed = user.jurisdictions().stream()
				.anyMatch(jurisdiction -> matchesLocationFilter(jurisdiction, provinceCode, wardCode));
		if (!allowed) {
			throw Errors.forbidden(ReportCaseErrors.JURISDICTION_DENIED);
		}
	}

	private static boolean matchesLocationFilter(Jurisdiction jurisdiction, String provinceCode, String wardCode) {
		if (ScopeLevel.is(jurisdiction.scopeLevel(), ScopeLevel.ALL)) {
			return true;
		}
		if (!matchesCode(jurisdiction.provinceCode(), provinceCode)) {
			return false;
		}
		if (wardCode == null) {
			return true;
		}
		return JurisdictionMatcher.matches(jurisdiction, provinceCode, wardCode);
	}

	private static boolean matchesCode(String expected, String actual) {
		return expected != null && expected.equals(actual);
	}
}
