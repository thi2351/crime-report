package com.crime_report.shared.config;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import com.crime_report.modules.reportCase.reporter.DecryptPermissionDenialAuditor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class SecurityAccessDeniedHandler implements AccessDeniedHandler {

	private final DecryptPermissionDenialAuditor decryptPermissionDenialAuditor;

	public SecurityAccessDeniedHandler(DecryptPermissionDenialAuditor decryptPermissionDenialAuditor) {
		this.decryptPermissionDenialAuditor = decryptPermissionDenialAuditor;
	}

	@Override
	public void handle(
			HttpServletRequest request,
			HttpServletResponse response,
			AccessDeniedException accessDeniedException) throws IOException {
		decryptPermissionDenialAuditor.auditIfDecryptDenied(request);
		response.sendError(HttpStatus.FORBIDDEN.value(), "Access denied");
	}
}
