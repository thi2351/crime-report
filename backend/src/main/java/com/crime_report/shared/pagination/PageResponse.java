package com.crime_report.shared.pagination;

import java.util.List;

/**
 * Generic paginated API/list result.
 */
public record PageResponse<T>(
		List<T> content,
		int page,
		int size,
		long totalElements,
		int totalPages) {

	public PageResponse {
		content = content == null ? List.of() : List.copyOf(content);
	}

	public static <T> PageResponse<T> of(List<T> content, PageRequest request, long totalElements) {
		int totalPages = request.size() == 0
				? 0
				: (int) Math.ceil((double) totalElements / request.size());
		return new PageResponse<>(content, request.page(), request.size(), totalElements, totalPages);
	}

	public static <T> PageResponse<T> empty(PageRequest request) {
		return of(List.of(), request, 0);
	}

	public boolean hasContent() {
		return !content.isEmpty();
	}

	public boolean isFirst() {
		return page <= 0;
	}

	public boolean isLast() {
		return totalPages == 0 || page >= totalPages - 1;
	}
}
