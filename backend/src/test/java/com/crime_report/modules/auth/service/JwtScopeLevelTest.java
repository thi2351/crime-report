package com.crime_report.modules.auth.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtScopeLevelTest {

	@Test
	void allMapsToNational() {
		assertThat(JwtTokenService.toJwtScopeLevel("ALL")).isEqualTo("NATIONAL");
	}

	@Test
	void wardMapsToWard() {
		assertThat(JwtTokenService.toJwtScopeLevel("WARD")).isEqualTo("WARD");
	}

	@Test
	void provinceMapsToProvince() {
		assertThat(JwtTokenService.toJwtScopeLevel("PROVINCE")).isEqualTo("PROVINCE");
	}

	@Test
	void nullReturnsNull() {
		assertThat(JwtTokenService.toJwtScopeLevel(null)).isNull();
	}

	@Test
	void blankReturnsNull() {
		assertThat(JwtTokenService.toJwtScopeLevel("   ")).isNull();
	}

	@Test
	void lowercaseInputIsNormalized() {
		assertThat(JwtTokenService.toJwtScopeLevel("ward")).isEqualTo("WARD");
		assertThat(JwtTokenService.toJwtScopeLevel("province")).isEqualTo("PROVINCE");
		assertThat(JwtTokenService.toJwtScopeLevel("all")).isEqualTo("NATIONAL");
	}
}
