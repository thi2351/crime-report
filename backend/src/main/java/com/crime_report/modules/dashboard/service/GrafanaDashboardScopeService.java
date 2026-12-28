package com.crime_report.modules.dashboard.service;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.domain.ScopeLevel;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseLocationFilterPolicy;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseLocationFilterPolicy.ValidatedLocationFilter;
import org.springframework.stereotype.Component;

@Component
public class GrafanaDashboardScopeService {

	private final InternalReportCaseLocationFilterPolicy locationFilterPolicy;

	public GrafanaDashboardScopeService(InternalReportCaseLocationFilterPolicy locationFilterPolicy) {
		this.locationFilterPolicy = locationFilterPolicy;
	}

	public record ScopeCapabilities(
			boolean canChangeProvince,
			boolean canChangeWard,
			String defaultProvinceCode,
			String defaultWardCode) {
	}

	public record ResolvedScope(
			ScopeCapabilities capabilities,
			ValidatedLocationFilter filter,
			String provinceIdForGrafana,
			String wardIdForGrafana) {
	}

	public ResolvedScope resolve(CurrentUser user, String provinceParam, String wardParam) {
		ScopeCapabilities capabilities = capabilities(user);
		String province = normalizeParam(provinceParam);
		String ward = normalizeParam(wardParam);

		if (!capabilities.canChangeProvince()) {
			province = capabilities.defaultProvinceCode();
		} else if (province == null && capabilities.defaultProvinceCode() != null) {
			province = capabilities.defaultProvinceCode();
		}

		if (!capabilities.canChangeWard()) {
			ward = capabilities.defaultWardCode();
		}

		ValidatedLocationFilter filter = locationFilterPolicy.validateAndNormalize(user, province, ward);
		return new ResolvedScope(
				capabilities,
				filter,
				toGrafanaVar(filter.provinceCode()),
				toGrafanaVar(filter.wardCode()));
	}

	public ScopeCapabilities capabilities(CurrentUser user) {
		if (user.hasScopeAll() || user.hasRole(RoleCode.ADMIN)) {
			return new ScopeCapabilities(true, true, null, null);
		}

		Jurisdiction narrowest = null;
		for (Jurisdiction jurisdiction : user.jurisdictions()) {
			if (narrowest == null || scopeRank(jurisdiction) > scopeRank(narrowest)) {
				narrowest = jurisdiction;
			}
		}
		if (narrowest == null) {
			return new ScopeCapabilities(false, false, null, null);
		}

		ScopeLevel scope = ScopeLevel.parse(narrowest.scopeLevel());
		if (scope == null) {
			return new ScopeCapabilities(false, false, narrowest.provinceCode(), narrowest.wardCode());
		}
		return switch (scope) {
			case ALL -> new ScopeCapabilities(true, true, null, null);
			case PROVINCE -> new ScopeCapabilities(false, true, narrowest.provinceCode(), null);
			case WARD -> new ScopeCapabilities(
					false,
					false,
					narrowest.provinceCode(),
					narrowest.wardCode());
		};
	}

	private static int scopeRank(Jurisdiction jurisdiction) {
		if (jurisdiction.scopeLevel() == null) {
			return 0;
		}
		ScopeLevel scope = ScopeLevel.parse(jurisdiction.scopeLevel());
		return scope == null ? 3 : scope.rank();
	}

	static String normalizeParam(String value) {
		if (value == null || value.isBlank() || "all".equalsIgnoreCase(value.trim())) {
			return null;
		}
		return value.trim();
	}

	static String toGrafanaVar(String code) {
		return code == null ? "" : code;
	}
}
