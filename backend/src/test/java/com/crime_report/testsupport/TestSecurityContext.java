package com.crime_report.testsupport;

import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public final class TestSecurityContext {

	private TestSecurityContext() {
	}

	public static void setJwt(Jwt jwt, JwtAuthenticationConverter converter) {
		SecurityContextHolder.getContext().setAuthentication(converter.convert(jwt));
	}

	public static void clear() {
		SecurityContextHolder.clearContext();
	}

	public static void setJwtToken(Jwt jwt) {
		SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
	}
}
