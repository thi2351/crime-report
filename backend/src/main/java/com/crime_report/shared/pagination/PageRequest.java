package com.crime_report.shared.pagination;

import java.util.List;

/**
 * Normalized page/size input for list queries (0-based page index).
 */
public record PageRequest(int page, int size) {

	public static final int DEFAULT_PAGE = 0;
	public static final int DEFAULT_SIZE = 20;
	public static final int MAX_SIZE = 100;

	public PageRequest {
		if (page < 0) {
			page = DEFAULT_PAGE;
		}
		if (size < 1) {
			size = DEFAULT_SIZE;
		}
		if (size > MAX_SIZE) {
			size = MAX_SIZE;
		}
	}

	public static PageRequest of(int page, int size) {
		return new PageRequest(page, size);
	}

	public static PageRequest firstPage() {
		return new PageRequest(DEFAULT_PAGE, DEFAULT_SIZE);
	}

	public int offset() {
		return page * size;
	}

	public int limit() {
		return size;
	}
}
