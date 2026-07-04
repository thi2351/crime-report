package com.crime_report.modules.dashboard.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(GrafanaProperties.class)
public class DashboardConfig {

	@Bean
	RestClient grafanaRestClient(GrafanaProperties properties) {
		return RestClient.builder()
				.baseUrl(properties.internalUrl())
				.build();
	}
}
