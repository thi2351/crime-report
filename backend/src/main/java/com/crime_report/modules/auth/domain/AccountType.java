package com.crime_report.modules.auth.domain;

public enum AccountType {
	CITIZEN("citizen"),
	INTERNAL("internal");

	private final String value;

	AccountType(String value) {
		this.value = value;
	}

	public String value() {
		return value;
	}

	public static AccountType fromValue(String value) {
		for (AccountType type : values()) {
			if (type.value.equalsIgnoreCase(value)) {
				return type;
			}
		}
		throw new IllegalArgumentException("Unknown account type: " + value);
	}
}
