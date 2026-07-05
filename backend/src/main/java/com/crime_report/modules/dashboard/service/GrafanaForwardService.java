package com.crime_report.modules.dashboard.service;

import com.crime_report.modules.dashboard.config.GrafanaProperties;
import com.crime_report.modules.dashboard.service.GrafanaProxySessionService.ProxySession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;

@Service
public class GrafanaForwardService {

	private static final Set<String> HOP_BY_HOP = Set.of(
			"connection", "keep-alive", "proxy-authenticate", "proxy-authorization",
			"te", "trailer", "transfer-encoding", "upgrade", "host", "content-length");

	private static final Set<String> STRIPPED_RESPONSE_HEADERS = Set.of(
			"x-frame-options", "content-security-policy", "content-security-policy-report-only");

	private static final String VAR_PROVINCE = "var-provinceId";
	private static final String VAR_WARD = "var-wardId";
	private static final String GRAFANA_LIVE_PATH = "api/live/ws";
	private static final String AUTH_PROXY_USER = "X-WEBAUTH-USER";
	private static final String AUTH_PROXY_ROLE = "X-WEBAUTH-ROLE";

	private final GrafanaProperties properties;
	private final RestClient grafanaRestClient;

	public GrafanaForwardService(GrafanaProperties properties, RestClient grafanaRestClient) {
		this.properties = properties;
		this.grafanaRestClient = grafanaRestClient;
	}

	public ResponseEntity<byte[]> forward(HttpServletRequest request, ProxySession session) throws IOException {
		String suffix = extractSuffixPath(request);
		if (isGrafanaLiveRequest(suffix)) {
			return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
		}
		URI targetUri = buildTargetUri(suffix, request, session);
		HttpMethod method = HttpMethod.valueOf(request.getMethod());
		byte[] body = readRequestBody(request);

		RestClient.RequestBodySpec spec = grafanaRestClient.method(method)
				.uri(targetUri)
				.headers(headers -> {
					copyRequestHeaders(request, headers);
					headers.set(AUTH_PROXY_USER, session.username());
					headers.set(AUTH_PROXY_ROLE, "Viewer");
					headers.set("X-Forwarded-Host", request.getHeader("Host"));
					headers.set("X-Forwarded-Proto", request.getScheme());
				});
		if (body != null && body.length > 0) {
			spec.body(body);
		}

		ResponseEntity<byte[]> upstream = spec.retrieve().toEntity(byte[].class);
		HttpHeaders responseHeaders = filterResponseHeaders(upstream.getHeaders());
		return ResponseEntity.status(upstream.getStatusCode())
				.headers(responseHeaders)
				.body(upstream.getBody());
	}

	private String extractSuffixPath(HttpServletRequest request) {
		String requestUri = request.getRequestURI();
		String prefix = properties.publicProxyBasePath();
		if (!prefix.endsWith("/")) {
			prefix = prefix + "/";
		}
		if (requestUri.startsWith(prefix)) {
			return requestUri.substring(prefix.length());
		}
		String base = properties.publicProxyBasePath();
		if (requestUri.equals(base)) {
			return "";
		}
		if (requestUri.startsWith(base + "/")) {
			return requestUri.substring(base.length() + 1);
		}
		return requestUri;
	}

	private URI buildTargetUri(String suffix, HttpServletRequest request, ProxySession session) {
		String subpath = normalizeBasePath(properties.publicProxyBasePath());
		String grafanaPath = suffix.isBlank() ? subpath : subpath + "/" + suffix;
		UriComponentsBuilder builder = UriComponentsBuilder.fromPath(grafanaPath);
		Enumeration<String> paramNames = request.getParameterNames();
		while (paramNames.hasMoreElements()) {
			String name = paramNames.nextElement();
			if (VAR_PROVINCE.equals(name) || VAR_WARD.equals(name)) {
				continue;
			}
			for (String value : request.getParameterValues(name)) {
				builder.queryParam(name, value);
			}
		}
		builder.queryParam(VAR_PROVINCE, session.provinceId());
		builder.queryParam(VAR_WARD, session.wardId());
		return builder.build(true).toUri();
	}

	private static byte[] readRequestBody(HttpServletRequest request) throws IOException {
		if (request.getContentLengthLong() == 0) {
			return null;
		}
		return request.getInputStream().readAllBytes();
	}

	private static void copyRequestHeaders(HttpServletRequest request, HttpHeaders headers) {
		Enumeration<String> headerNames = request.getHeaderNames();
		while (headerNames.hasMoreElements()) {
			String name = headerNames.nextElement();
			if (HOP_BY_HOP.contains(name.toLowerCase())) {
				continue;
			}
			if (HttpHeaders.COOKIE.equalsIgnoreCase(name)
					|| HttpHeaders.AUTHORIZATION.equalsIgnoreCase(name)) {
				continue;
			}
			List<String> values = java.util.Collections.list(request.getHeaders(name));
			headers.addAll(name, values);
		}
	}

	private HttpHeaders filterResponseHeaders(HttpHeaders upstream) {
		HttpHeaders filtered = new HttpHeaders();
		String proxyBase = normalizeBasePath(properties.publicProxyBasePath());
		upstream.forEach((name, values) -> {
			String lower = name.toLowerCase();
			if (HOP_BY_HOP.contains(lower)) {
				return;
			}
			if (HttpHeaders.SET_COOKIE.equalsIgnoreCase(name)) {
				return;
			}
			if (STRIPPED_RESPONSE_HEADERS.contains(lower)) {
				return;
			}
			if (HttpHeaders.LOCATION.equalsIgnoreCase(name)) {
				for (String value : values) {
					filtered.add(HttpHeaders.LOCATION, rewriteLocation(value, proxyBase));
				}
				return;
			}
			filtered.addAll(name, values);
		});
		return filtered;
	}

	static String rewriteLocation(String location, String proxyBase) {
		if (location == null || location.isBlank()) {
			return location;
		}
		if (location.startsWith(proxyBase)) {
			return location;
		}
		int schemeIdx = location.indexOf("://");
		if (schemeIdx > 0) {
			int pathStart = location.indexOf('/', schemeIdx + 3);
			if (pathStart < 0) {
				return proxyBase + "/";
			}
			String path = location.substring(pathStart);
			if (path.startsWith(proxyBase)) {
				return path;
			}
			if (path.equals("/")) {
				return proxyBase + "/";
			}
			if (path.startsWith("/")) {
				return proxyBase + path;
			}
			return location;
		}
		if (location.equals("/")) {
			return proxyBase + "/";
		}
		if (location.startsWith("/")) {
			return proxyBase + location;
		}
		return location;
	}

	private static String normalizeBasePath(String basePath) {
		if (basePath.endsWith("/")) {
			return basePath.substring(0, basePath.length() - 1);
		}
		return basePath;
	}

	private static boolean isGrafanaLiveRequest(String suffix) {
		return GRAFANA_LIVE_PATH.equals(suffix) || suffix.startsWith(GRAFANA_LIVE_PATH + "/");
	}
}
