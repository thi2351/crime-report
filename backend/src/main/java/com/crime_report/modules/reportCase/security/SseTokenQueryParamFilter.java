package com.crime_report.modules.reportCase.security;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Native {@code EventSource} cannot set an {@code Authorization} header, so the live-notifications
 * SSE endpoint accepts the access token as a query param instead. This filter rewrites it into a real
 * {@code Authorization: Bearer} header (only when one isn't already present) so the existing
 * {@code oauth2ResourceServer().jwt(...)} chain performs the actual validation and role mapping
 * exactly as it does for every other request — no auth logic is duplicated here.
 */
@Component
public class SseTokenQueryParamFilter extends OncePerRequestFilter {

	private static final String LIVE_NOTIFICATIONS_PATH = "/api/internal/live-notifications";
	private static final String TOKEN_PARAM = "access_token";

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		// getServletPath() (not getRequestURI()) so this doesn't silently break if the app is ever
		// deployed behind a servlet context path; trailing-slash tolerant since exact equality would
		// otherwise reject "/api/internal/live-notifications/" while Spring Security's "/**" matcher
		// still requires authentication for it, causing an unexplained 401.
		String path = request.getServletPath();
		String normalized = path.endsWith("/") && path.length() > 1
				? path.substring(0, path.length() - 1)
				: path;
		return !LIVE_NOTIFICATIONS_PATH.equals(normalized);
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		String token = request.getParameter(TOKEN_PARAM);
		HttpServletRequest effectiveRequest = request;
		if (token != null && !token.isBlank() && request.getHeader(HttpHeaders.AUTHORIZATION) == null) {
			effectiveRequest = new BearerHeaderRequestWrapper(request, token);
		}
		filterChain.doFilter(effectiveRequest, response);
	}

	private static final class BearerHeaderRequestWrapper extends HttpServletRequestWrapper {

		private final String bearerValue;

		BearerHeaderRequestWrapper(HttpServletRequest request, String token) {
			super(request);
			this.bearerValue = "Bearer " + token;
		}

		@Override
		public String getHeader(String name) {
			if (HttpHeaders.AUTHORIZATION.equalsIgnoreCase(name)) {
				return bearerValue;
			}
			return super.getHeader(name);
		}

		@Override
		public Enumeration<String> getHeaders(String name) {
			if (HttpHeaders.AUTHORIZATION.equalsIgnoreCase(name)) {
				return Collections.enumeration(List.of(bearerValue));
			}
			return super.getHeaders(name);
		}

		@Override
		public Enumeration<String> getHeaderNames() {
			List<String> names = Collections.list(super.getHeaderNames());
			if (names.stream().noneMatch(HttpHeaders.AUTHORIZATION::equalsIgnoreCase)) {
				names.add(HttpHeaders.AUTHORIZATION);
			}
			return Collections.enumeration(names);
		}
	}
}
