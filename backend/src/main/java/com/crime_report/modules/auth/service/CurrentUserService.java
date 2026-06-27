package com.crime_report.modules.auth.service;

import com.crime_report.shared.exception.AuthErrors;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class CurrentUserService {

	private final JwtTokenService jwtTokenService;

	public CurrentUserService(JwtTokenService jwtTokenService) {
		this.jwtTokenService = jwtTokenService;
	}

	public Optional<CurrentUser> getCurrentUser() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (!(authentication instanceof JwtAuthenticationToken jwtAuth)) {
			return Optional.empty();
		}
		Jwt jwt = jwtAuth.getToken();
		if (!JwtTokenService.TOKEN_TYPE_ACCESS.equals(jwt.getClaimAsString(JwtTokenService.CLAIM_TOKEN_TYPE))) {
			return Optional.empty();
		}
		return Optional.of(jwtTokenService.fromJwt(jwt));
	}

	public CurrentUser requireCurrentUser() {
		return getCurrentUser().orElseThrow(() -> Errors.unauthorized(AuthErrors.AUTHENTICATION_REQUIRED));
	}
}
