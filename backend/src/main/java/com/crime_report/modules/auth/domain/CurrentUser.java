package com.crime_report.modules.auth.domain;

import java.util.List;
import java.util.UUID;

import com.crime_report.modules.auth.domain.ScopeLevel;

public record CurrentUser(
		UUID id,
		String username,
		AccountType accountType,
		List<RoleCode> roles,
		List<Jurisdiction> jurisdictions) {

	public CurrentUser {
		jurisdictions = jurisdictions != null ? jurisdictions : List.of();
	}

	public boolean hasRole(RoleCode role) {
		return roles.contains(role);
	}

	/**
	 * National scope: {@code ADMIN} role or any jurisdiction with {@code scope_level = ALL}.
	 * Province/district commanders are not national scope.
	 */
	public boolean hasScopeAll() {
		if (roles.contains(RoleCode.ADMIN)) {
			return true;
		}
		return jurisdictions.stream()
				.anyMatch(j -> ScopeLevel.is(j.scopeLevel(), ScopeLevel.ALL));
	}
}
