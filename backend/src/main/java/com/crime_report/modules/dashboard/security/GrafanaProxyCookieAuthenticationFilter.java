package com.crime_report.modules.dashboard.security;

import com.crime_report.modules.dashboard.config.GrafanaProperties;
import com.crime_report.modules.dashboard.service.GrafanaProxySessionService;
import com.crime_report.modules.dashboard.service.GrafanaProxySessionService.ProxySession;
import com.crime_report.shared.exception.ValidatorException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Grafana iframe sub-requests cannot send {@code Authorization: Bearer}. They authenticate via the
 * HttpOnly {@code GRAFANA_PROXY} cookie issued by {@code POST /grafana-session}.
 */
@Component
public class GrafanaProxyCookieAuthenticationFilter extends OncePerRequestFilter {

	private final GrafanaProperties properties;
	private final GrafanaProxySessionService sessionService;

	public GrafanaProxyCookieAuthenticationFilter(
			GrafanaProperties properties,
			GrafanaProxySessionService sessionService) {
		this.properties = properties;
		this.sessionService = sessionService;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getRequestURI();
		String prefix = properties.publicProxyBasePath();
		return !path.startsWith(prefix + "/") && !path.equals(prefix);
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		if (SecurityContextHolder.getContext().getAuthentication() == null) {
			String cookieValue = readCookie(request, properties.sessionCookieName());
			try {
				ProxySession session = sessionService.requireValidSession(cookieValue);
				var authentication = new UsernamePasswordAuthenticationToken(
						session.username(), null, List.of());
				authentication.setDetails(session);
				SecurityContextHolder.getContext().setAuthentication(authentication);
			} catch (ValidatorException ignored) {
				// Leave unauthenticated; SecurityConfig requires authenticated() → 401.
			}
		}
		filterChain.doFilter(request, response);
	}

	private static String readCookie(HttpServletRequest request, String name) {
		if (request.getCookies() == null) {
			return null;
		}
		for (Cookie cookie : request.getCookies()) {
			if (name.equals(cookie.getName())) {
				return cookie.getValue();
			}
		}
		return null;
	}
}
