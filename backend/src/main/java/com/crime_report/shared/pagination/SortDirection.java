package com.crime_report.shared.pagination;

/**
 * Sort direction for paginated list queries.
 */
public enum SortDirection {
	ASC,
	DESC;

	public static SortDirection from(String value) {
		if (value != null && value.equalsIgnoreCase("asc")) {
			return ASC;
		}
		return DESC;
	}

	public String toSqlKeyword() {
		return name();
	}
}
