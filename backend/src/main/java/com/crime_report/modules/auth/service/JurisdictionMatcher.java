package com.crime_report.modules.auth.service;

import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.domain.ScopeLevel;

public final class JurisdictionMatcher {

	private JurisdictionMatcher() {
	}

	/**
	 * Two-tier hierarchy: ALL → PROVINCE → WARD.
	 * District tier has been removed following Vietnam's administrative reform.
	 */
	public static boolean matches(
			Jurisdiction jurisdiction, String provinceCode, String wardCode) {
		if (ScopeLevel.is(jurisdiction.scopeLevel(), ScopeLevel.ALL)) {
			return true;
		}
		if (!matchesCode(jurisdiction.provinceCode(), provinceCode)) {
			return false;
		}
		if (ScopeLevel.is(jurisdiction.scopeLevel(), ScopeLevel.PROVINCE)) {
			return true;
		}
		if (ScopeLevel.is(jurisdiction.scopeLevel(), ScopeLevel.WARD)) {
			if (jurisdiction.wardCode() == null || jurisdiction.wardCode().isBlank()) {
				return true;
			}
			return matchesCode(jurisdiction.wardCode(), wardCode);
		}
		return false;
	}

	public static String sqlPredicate(String tableAlias, Jurisdiction jurisdiction, java.util.List<Object> params) {
		if (ScopeLevel.is(jurisdiction.scopeLevel(), ScopeLevel.ALL)) {
			return "1=1";
		}
		String prefix = tableAlias + ".";
		StringBuilder predicate = new StringBuilder("(" + prefix + "province_code = ?");
		params.add(jurisdiction.provinceCode());
		if (ScopeLevel.is(jurisdiction.scopeLevel(), ScopeLevel.PROVINCE)) {
			predicate.append(")");
			return predicate.toString();
		}
		if (jurisdiction.wardCode() != null && !jurisdiction.wardCode().isBlank()) {
			predicate.append(" AND ").append(prefix).append("ward_code = ?)");
			params.add(jurisdiction.wardCode());
		} else {
			predicate.append(")");
		}
		return predicate.toString();
	}

	private static boolean matchesCode(String expected, String actual) {
		return expected != null && expected.equals(actual);
	}
}
