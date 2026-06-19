package com.crime_report.modules.auth.webmodels;

public record AuthResponse(
		String accessToken,
		String refreshToken,
		String tokenType,
		long expiresInSeconds,
		UserProfileResponse user) {
}
