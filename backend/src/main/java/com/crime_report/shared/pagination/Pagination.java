package com.crime_report.shared.pagination;

import java.util.List;
import java.util.function.LongSupplier;

/**
 * Shared helpers for JDBC/JPA list queries that need {@code COUNT(*)} + {@code LIMIT/OFFSET}.
 */
public final class Pagination {

	private Pagination() {
	}

	public static <T> PageResponse<T> query(
			PageRequest request,
			LongSupplier countQuery,
			PageFetcher<T> fetchQuery) {
		long total = countQuery.getAsLong();
		if (total == 0) {
			return PageResponse.empty(request);
		}
		List<T> content = fetchQuery.fetch(request.offset(), request.limit());
		return PageResponse.of(content, request, total);
	}

	@FunctionalInterface
	public interface PageFetcher<T> {
		List<T> fetch(int offset, int limit);
	}
}
