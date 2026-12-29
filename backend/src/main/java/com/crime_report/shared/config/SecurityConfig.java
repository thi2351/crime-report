package com.crime_report.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.dashboard.security.GrafanaProxyCookieAuthenticationFilter;
import com.crime_report.modules.reportCase.activity.SseTokenQueryParamFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

	private final JwtAuthenticationConverter jwtAuthenticationConverter;
	private final GrafanaProxyCookieAuthenticationFilter grafanaProxyCookieAuthenticationFilter;
	private final SseTokenQueryParamFilter sseTokenQueryParamFilter;
	private final SecurityAccessDeniedHandler securityAccessDeniedHandler;

	public SecurityConfig(
			JwtAuthenticationConverter jwtAuthenticationConverter,
			GrafanaProxyCookieAuthenticationFilter grafanaProxyCookieAuthenticationFilter,
			SseTokenQueryParamFilter sseTokenQueryParamFilter,
			SecurityAccessDeniedHandler securityAccessDeniedHandler) {
		this.jwtAuthenticationConverter = jwtAuthenticationConverter;
		this.grafanaProxyCookieAuthenticationFilter = grafanaProxyCookieAuthenticationFilter;
		this.sseTokenQueryParamFilter = sseTokenQueryParamFilter;
		this.securityAccessDeniedHandler = securityAccessDeniedHandler;
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		return http
				.csrf(csrf -> csrf.disable())
				.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/api/auth/register", "/api/auth/login", "/api/auth/refresh").permitAll()
						.requestMatchers("/api/public/**").permitAll()
						.requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
						.requestMatchers(HttpMethod.POST, "/api/internal/report-cases/*/lock/release-beacon").permitAll()
						.requestMatchers("/api/auth/me").authenticated()
						.requestMatchers("/api/citizen/**").hasRole("CITIZEN")
						.requestMatchers("/api/internal/dashboard/grafana/**").authenticated()
						.requestMatchers("/api/internal/dashboard/**").hasAnyRole("COMMANDER", "ADMIN")
						.requestMatchers("/api/internal/**").hasAnyRole(
								"DUTY_OFFICER", "INVESTIGATOR", "DISPATCHER", "COMMANDER", "ADMIN")
						.anyRequest().denyAll())
				.addFilterBefore(grafanaProxyCookieAuthenticationFilter, BearerTokenAuthenticationFilter.class)
				.addFilterBefore(sseTokenQueryParamFilter, BearerTokenAuthenticationFilter.class)
				.oauth2ResourceServer(oauth2 -> oauth2
						.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
						.accessDeniedHandler(securityAccessDeniedHandler))
				.exceptionHandling(ex -> ex
						.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
						.accessDeniedHandler(securityAccessDeniedHandler))
				.build();
	}
}
