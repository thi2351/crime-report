package com.crime_report.modules.dashboard.controller;

import com.crime_report.modules.dashboard.service.GrafanaForwardService;
import com.crime_report.modules.dashboard.service.GrafanaProxySessionService.ProxySession;
import com.crime_report.shared.exception.AuthErrors;
import com.crime_report.shared.exception.Errors;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import java.io.IOException;

@Controller
@RequestMapping("/api/internal/dashboard/grafana")
public class GrafanaDashboardProxyController {

	private final GrafanaForwardService forwardService;

	public GrafanaDashboardProxyController(GrafanaForwardService forwardService) {
		this.forwardService = forwardService;
	}

	@RequestMapping("/**")
	public ResponseEntity<byte[]> proxy(HttpServletRequest request) throws IOException {
		ProxySession session = requireProxySession();
		return forwardService.forward(request, session);
	}

	private static ProxySession requireProxySession() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getDetails() instanceof ProxySession session) {
			return session;
		}
		throw Errors.unauthorized(AuthErrors.AUTHENTICATION_REQUIRED);
	}
}
