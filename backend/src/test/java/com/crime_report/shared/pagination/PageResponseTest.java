package com.crime_report.shared.pagination;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PageResponseTest {

	@Test
	void buildsMetadataFromTotalElements() {
		var request = PageRequest.of(1, 10);
		var response = PageResponse.of(List.of("a", "b"), request, 25);

		assertThat(response.content()).containsExactly("a", "b");
		assertThat(response.page()).isEqualTo(1);
		assertThat(response.size()).isEqualTo(10);
		assertThat(response.totalElements()).isEqualTo(25);
		assertThat(response.totalPages()).isEqualTo(3);
		assertThat(response.isFirst()).isFalse();
		assertThat(response.isLast()).isFalse();
	}

	@Test
	void emptyPageHasNoContent() {
		var response = PageResponse.empty(PageRequest.firstPage());
		assertThat(response.hasContent()).isFalse();
		assertThat(response.totalPages()).isZero();
		assertThat(response.isFirst()).isTrue();
		assertThat(response.isLast()).isTrue();
	}
}
