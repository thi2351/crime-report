package com.crime_report.modules.dashboard.webmodels;

public record GrafanaEmbedConfigResponse(
		String iframeBasePath,
		String dashboardUid,
		String dashboardSlug,
		String provinceId,
		String wardId,
		boolean canChangeProvince,
		boolean canChangeWard,
		String iframePath) {
}
