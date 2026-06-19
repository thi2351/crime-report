package com.crime_report.shared.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

class PageRequestTest {

	@Test
	void normalizesInvalidValues() {
		var request = PageRequest.of(-1, 0);
		assertThat(request.page()).isZero();
		assertThat(request.size()).isEqualTo(PageRequest.DEFAULT_SIZE);
		assertThat(request.offset()).isZero();
	}

	@Test
	void capsMaxSize() {
		var request = PageRequest.of(0, 500);
		assertThat(request.size()).isEqualTo(PageRequest.MAX_SIZE);
	}

	@Test
	void offsetForLaterPages() {
		var request = PageRequest.of(2, 10);
		assertThat(request.offset()).isEqualTo(20);
		assertThat(request.limit()).isEqualTo(10);
	}
}
