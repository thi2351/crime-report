package com.crime_report.modules.auth.domain;

public enum ScopeLevel {
	ALL,
	PROVINCE,
	WARD;

	public static ScopeLevel parse(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return ScopeLevel.valueOf(value.trim().toUpperCase());
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}

	public static boolean is(String value, ScopeLevel expected) {
		return parse(value) == expected;
	}

	public int rank() {
		return switch (this) {
			case ALL -> 0;
			case PROVINCE -> 1;
			case WARD -> 2;
		};
	}
}
