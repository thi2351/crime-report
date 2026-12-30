package com.crime_report.modules.dashboard.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.grafana")
public record GrafanaProperties(
		String internalUrl,
		String publicProxyBasePath,
		String dashboardUid,
		String dashboardSlug,
		String sessionCookieName,
		Duration sessionTtl,
		Boolean cookieSecure) {

	public GrafanaProperties {
		if (internalUrl == null || internalUrl.isBlank()) {
			internalUrl = "http://localhost:3001";
		}
		if (publicProxyBasePath == null || publicProxyBasePath.isBlank()) {
			publicProxyBasePath = "/api/internal/dashboard/grafana";
		}
		if (dashboardUid == null || dashboardUid.isBlank()) {
			dashboardUid = "ffqt9q8wsc1s0c";
		}
		if (dashboardSlug == null || dashboardSlug.isBlank()) {
			dashboardSlug = "crime-report-number";
		}
		if (sessionCookieName == null || sessionCookieName.isBlank()) {
			sessionCookieName = "GRAFANA_PROXY";
		}
		if (sessionTtl == null) {
			sessionTtl = Duration.ofHours(1);
		}
		if (cookieSecure == null) {
			cookieSecure = false;
		}
	}
}
