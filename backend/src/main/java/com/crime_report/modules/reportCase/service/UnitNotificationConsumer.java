package com.crime_report.modules.reportCase.service;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.crime_report.modules.dispatch.docentities.repository.DutyShiftJdbcRepository;
import com.crime_report.modules.dispatch.domain.DutyShiftRow;
import com.crime_report.modules.reportCase.docEntities.repository.UnitNotificationJdbcRepository;
import com.crime_report.shared.config.KafkaConfig;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
@Profile("!test")
public class UnitNotificationConsumer {

	private static final Logger log = LoggerFactory.getLogger(UnitNotificationConsumer.class);
	private static final Set<String> NOTIFIABLE_EVENT_TYPES = Set.of("ROUTING_ACCEPTED", "INVESTIGATION_HANDOFF");

	private final DutyShiftJdbcRepository dutyShiftRepository;
	private final UnitNotificationJdbcRepository unitNotificationRepository;
	private final JsonMapper jsonMapper;

	public UnitNotificationConsumer(
			DutyShiftJdbcRepository dutyShiftRepository,
			UnitNotificationJdbcRepository unitNotificationRepository,
			JsonMapper jsonMapper) {
		this.dutyShiftRepository = dutyShiftRepository;
		this.unitNotificationRepository = unitNotificationRepository;
		this.jsonMapper = jsonMapper;
	}

	@KafkaListener(topics = KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC, groupId = "unit-notification")
	public void onMessage(String message) {
		JsonNode envelope = jsonMapper.readTree(message);
		String eventType = envelope.path("eventType").asString(null);
		if (eventType == null || !NOTIFIABLE_EVENT_TYPES.contains(eventType)) {
			return;
		}
		String actorUnitIdText = envelope.path("actorUnitId").asString(null);
		if (actorUnitIdText == null) {
			return;
		}

		UUID sourceEventId = UUID.fromString(envelope.path("id").asString());
		UUID caseId = UUID.fromString(envelope.path("caseId").asString());
		UUID unitId = UUID.fromString(actorUnitIdText);
		// Resolve on-duty officers as of when the event actually happened, not when this
		// message happens to be consumed — under relay backlog or a retry/redelivery, using
		// Instant.now() here could skip an officer who was on duty at event time, or notify
		// one whose shift only started afterward.
		Instant eventTime = Instant.parse(envelope.path("createdAt").asString());

		List<DutyShiftRow> onDutyOfficers = dutyShiftRepository.listActiveAtUnit(unitId, eventTime);
		if (onDutyOfficers.isEmpty()) {
			log.info("No on-duty officers to notify for unit {} at event time {} (event {})",
					unitId, eventTime, sourceEventId);
			return;
		}
		Instant recordedAt = Instant.now();
		for (DutyShiftRow shift : onDutyOfficers) {
			unitNotificationRepository.insertIfAbsent(
					UUID.randomUUID(),
					unitId,
					shift.userId(),
					caseId,
					sourceEventId,
					eventType,
					recordedAt);
		}
	}
}
