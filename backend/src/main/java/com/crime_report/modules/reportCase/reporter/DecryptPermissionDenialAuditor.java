package com.crime_report.modules.reportCase.reporter;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.crime_report.modules.auth.service.CurrentUserService;

import jakarta.servlet.http.HttpServletRequest;

@Component
public class DecryptPermissionDenialAuditor {

	private static final Pattern DECRYPT_PATH = Pattern.compile(
			"^/api/internal/report-cases/([0-9a-fA-F-]{36})/reporter-identity/decrypt$");

	private final CurrentUserService currentUserService;
	private final ReporterIdentityAccessLogWriter accessLogWriter;

	public DecryptPermissionDenialAuditor(
			CurrentUserService currentUserService,
			ReporterIdentityAccessLogWriter accessLogWriter) {
		this.currentUserService = currentUserService;
		this.accessLogWriter = accessLogWriter;
	}

	public void auditIfDecryptDenied(HttpServletRequest request) {
		if (request == null || !"POST".equalsIgnoreCase(request.getMethod())) {
			return;
		}
		Matcher matcher = DECRYPT_PATH.matcher(request.getRequestURI());
		if (!matcher.matches()) {
			return;
		}
		currentUserService.getCurrentUser().ifPresent(user -> accessLogWriter.write(
				UUID.fromString(matcher.group(1)),
				null,
				user.id(),
				ReporterIdentityAccessLogWriter.OUTCOME_DENIED,
				"missing permission",
				clientIp(request)));
	}

	private static String clientIp(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-For");
		if (forwarded != null && !forwarded.isBlank()) {
			return forwarded.split(",")[0].trim();
		}
		return request.getRemoteAddr();
	}
}
