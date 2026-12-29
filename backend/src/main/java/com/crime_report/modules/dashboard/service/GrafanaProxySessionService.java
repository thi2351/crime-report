package com.crime_report.modules.dashboard.service;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.dashboard.config.GrafanaProperties;
import com.crime_report.modules.dashboard.service.GrafanaDashboardScopeService.ResolvedScope;
import com.crime_report.shared.exception.AuthErrors;
import com.crime_report.shared.exception.Errors;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class GrafanaProxySessionService {

	private static final String TOKEN_TYPE = "grafana_proxy";
	private static final String CLAIM_USERNAME = "username";
	private static final String CLAIM_PROVINCE = "province_id";
	private static final String CLAIM_WARD = "ward_id";
	private static final String CLAIM_TOKEN_TYPE = "token_type";

	private final GrafanaProperties properties;
	private final JwtEncoder jwtEncoder;
	private final JwtDecoder jwtDecoder;

	public GrafanaProxySessionService(
			GrafanaProperties properties,
			JwtEncoder jwtEncoder,
			JwtDecoder jwtDecoder) {
		this.properties = properties;
		this.jwtEncoder = jwtEncoder;
		this.jwtDecoder = jwtDecoder;
	}

	public record ProxySession(
			String username,
			String provinceId,
			String wardId,
			Instant expiresAt) {
	}

	public String createSessionToken(CurrentUser user, ResolvedScope scope) {
		Instant now = Instant.now();
		Instant expiresAt = now.plus(properties.sessionTtl());
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.subject(user.id().toString())
				.issuedAt(now)
				.expiresAt(expiresAt)
				.claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE)
				.claim(CLAIM_USERNAME, user.username())
				.claim(CLAIM_PROVINCE, scope.provinceIdForGrafana())
				.claim(CLAIM_WARD, scope.wardIdForGrafana())
				.build();
		return jwtEncoder.encode(JwtEncoderParameters.from(
				JwsHeader.with(org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256).build(),
				claims)).getTokenValue();
	}

	public ResponseCookie buildSessionCookie(String token) {
		return ResponseCookie.from(properties.sessionCookieName(), token)
				.httpOnly(true)
				.secure(Boolean.TRUE.equals(properties.cookieSecure()))
				.path(properties.publicProxyBasePath())
				.sameSite("Lax")
				.maxAge(properties.sessionTtl())
				.build();
	}

	public ProxySession requireValidSession(String cookieValue) {
		if (cookieValue == null || cookieValue.isBlank()) {
			throw Errors.unauthorized(AuthErrors.AUTHENTICATION_REQUIRED);
		}
		Jwt jwt = jwtDecoder.decode(cookieValue);
		if (!TOKEN_TYPE.equals(jwt.getClaimAsString(CLAIM_TOKEN_TYPE))) {
			throw Errors.invalidToken();
		}
		return new ProxySession(
				jwt.getClaimAsString(CLAIM_USERNAME),
				nullToEmpty(jwt.getClaimAsString(CLAIM_PROVINCE)),
				nullToEmpty(jwt.getClaimAsString(CLAIM_WARD)),
				jwt.getExpiresAt());
	}

	private static String nullToEmpty(String value) {
		return value == null ? "" : value;
	}
}
