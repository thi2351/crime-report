package com.crime_report.modules.auth.service;

import com.crime_report.modules.auth.domain.Jurisdiction;

public final class JurisdictionMatcher {

	private JurisdictionMatcher() {
	}

	/**
	 * Two-tier hierarchy: ALL → PROVINCE → WARD.
	 * District tier has been removed following Vietnam's administrative reform.
	 */
	public static boolean matches(
			Jurisdiction jurisdiction, String provinceCode, String wardCode) {
		if ("ALL".equalsIgnoreCase(jurisdiction.scopeLevel())) {
			return true;
		}
		if (!matchesCode(jurisdiction.provinceCode(), provinceCode)) {
			return false;
		}
		if ("PROVINCE".equalsIgnoreCase(jurisdiction.scopeLevel())) {
			return true;
		}
		if ("WARD".equalsIgnoreCase(jurisdiction.scopeLevel())) {
			if (jurisdiction.wardCode() == null || jurisdiction.wardCode().isBlank()) {
				return true;
			}
			return matchesCode(jurisdiction.wardCode(), wardCode);
		}
		return false;
	}

	/**
	 * {@code ::varchar} casts: province_code/ward_code are INTEGER in Postgres (V28) but the JDBC
	 * driver binds the incoming String param typed as varchar, so a bare {@code =} has no matching
	 * operator (int vs varchar). Casting the column side keeps this working identically against the
	 * H2 test schema, where these columns are still VARCHAR.
	 */
	public static String sqlPredicate(String tableAlias, Jurisdiction jurisdiction, java.util.List<Object> params) {
		if ("ALL".equalsIgnoreCase(jurisdiction.scopeLevel())) {
			return "1=1";
		}
		String prefix = tableAlias + ".";
		StringBuilder predicate = new StringBuilder("(" + prefix + "province_code::varchar = ?");
		params.add(jurisdiction.provinceCode());
		if ("PROVINCE".equalsIgnoreCase(jurisdiction.scopeLevel())) {
			predicate.append(")");
			return predicate.toString();
		}
		if (jurisdiction.wardCode() != null && !jurisdiction.wardCode().isBlank()) {
			predicate.append(" AND ").append(prefix).append("ward_code::varchar = ?)");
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
