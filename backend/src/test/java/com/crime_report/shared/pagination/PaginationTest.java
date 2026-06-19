package com.crime_report.shared.pagination;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PaginationTest {

	@Test
	void querySkipsFetchWhenCountIsZero() {
		var request = PageRequest.firstPage();
		boolean[] fetched = { false };

		var response = Pagination.query(
				request,
				() -> 0,
				(offset, limit) -> {
					fetched[0] = true;
					return List.of("x");
				});

		assertThat(fetched[0]).isFalse();
		assertThat(response.totalElements()).isZero();
		assertThat(response.content()).isEmpty();
	}

	@Test
	void queryReturnsSliceAndTotal() {
		var request = PageRequest.of(1, 2);

		var response = Pagination.query(
				request,
				() -> 5,
				(offset, limit) -> List.of("c", "d"));

		assertThat(response.content()).containsExactly("c", "d");
		assertThat(response.totalElements()).isEqualTo(5);
		assertThat(response.totalPages()).isEqualTo(3);
	}
}
