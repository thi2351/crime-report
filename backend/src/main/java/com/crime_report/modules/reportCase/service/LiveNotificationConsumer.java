package com.crime_report.modules.reportCase.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.crime_report.shared.config.KafkaConfig;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
@Profile("!test")
public class LiveNotificationConsumer {

	private static final Logger log = LoggerFactory.getLogger(LiveNotificationConsumer.class);

	private final LiveNotificationRegistry registry;
	private final JsonMapper jsonMapper;

	public LiveNotificationConsumer(LiveNotificationRegistry registry, JsonMapper jsonMapper) {
		this.registry = registry;
		this.jsonMapper = jsonMapper;
	}

	@KafkaListener(topics = KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC, groupId = "live-notifications")
	public void onMessage(String message) {
		JsonNode envelope = jsonMapper.readTree(message);
		// Mirrors CaseEventQueryService.getCaseTimeline's existing filter — events not visible to
		// the case team must not be pushed live either, or the SSE channel would leak them past the
		// same restriction the REST timeline endpoint already enforces.
		if (!envelope.path("visibleToCaseTeam").asBoolean(true)) {
			return;
		}
		String provinceCode = envelope.path("provinceCode").asString(null);
		if (provinceCode == null) {
			// Can't jurisdiction-scope without it; skip rather than broadcast unscoped to everyone.
			log.warn("Dropping case-lifecycle event {} from live push: no provinceCode in envelope",
					envelope.path("id").asString(null));
			return;
		}
		String wardCode = envelope.path("wardCode").asString(null);
		registry.broadcast(provinceCode, wardCode, message);
	}
}
