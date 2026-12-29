package com.crime_report.modules.dashboard.controller;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dashboard.config.GrafanaProperties;
import com.crime_report.modules.dashboard.service.GrafanaDashboardScopeService;
import com.crime_report.modules.dashboard.service.GrafanaDashboardScopeService.ResolvedScope;
import com.crime_report.modules.dashboard.service.GrafanaProxySessionService;
import com.crime_report.modules.dashboard.webmodels.GrafanaEmbedConfigResponse;
import com.crime_report.modules.dashboard.webmodels.GrafanaEmbedSessionRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/internal/dashboard")
public class DashboardController {

	private final CurrentUserService currentUserService;
	private final GrafanaProperties grafanaProperties;
	private final GrafanaDashboardScopeService scopeService;
	private final GrafanaProxySessionService sessionService;

	public DashboardController(
			CurrentUserService currentUserService,
			GrafanaProperties grafanaProperties,
			GrafanaDashboardScopeService scopeService,
			GrafanaProxySessionService sessionService) {
		this.currentUserService = currentUserService;
		this.grafanaProperties = grafanaProperties;
		this.scopeService = scopeService;
		this.sessionService = sessionService;
	}

	@PreAuthorize("hasAnyRole('COMMANDER','ADMIN')")
	@GetMapping("/grafana-embed-config")
	public GrafanaEmbedConfigResponse grafanaEmbedConfig(
			@RequestParam(required = false) String provinceId,
			@RequestParam(required = false) String wardId) {
		var user = currentUserService.requireCurrentUser();
		ResolvedScope scope = scopeService.resolve(user, provinceId, wardId);
		return toEmbedConfig(scope);
	}

	@PreAuthorize("hasAnyRole('COMMANDER','ADMIN')")
	@PostMapping("/grafana-session")
	public ResponseEntity<Void> grafanaSession(@RequestBody(required = false) GrafanaEmbedSessionRequest body) {
		var user = currentUserService.requireCurrentUser();
		String provinceId = body != null ? body.provinceId() : null;
		String wardId = body != null ? body.wardId() : null;
		ResolvedScope scope = scopeService.resolve(user, provinceId, wardId);
		String token = sessionService.createSessionToken(user, scope);
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, sessionService.buildSessionCookie(token).toString())
				.build();
	}

	private static final String EMBED_VIEW_PARAMS =
			"&kiosk&theme=light&_dash.hideVariables=true";

	private GrafanaEmbedConfigResponse toEmbedConfig(ResolvedScope scope) {
		String base = grafanaProperties.publicProxyBasePath();
		String uid = grafanaProperties.dashboardUid();
		String slug = grafanaProperties.dashboardSlug();
		String iframePath = base + "/d/" + uid + "/" + slug
				+ "?orgId=1"
				+ EMBED_VIEW_PARAMS
				+ "&var-provinceId=" + scope.provinceIdForGrafana()
				+ "&var-wardId=" + scope.wardIdForGrafana();
		return new GrafanaEmbedConfigResponse(
				base,
				uid,
				slug,
				scope.provinceIdForGrafana(),
				scope.wardIdForGrafana(),
				scope.capabilities().canChangeProvince(),
				scope.capabilities().canChangeWard(),
				iframePath);
	}
}
