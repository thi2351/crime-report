package com.crime_report.modules.reportCase.service;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.crime_report.modules.reportCase.docEntities.repository.CaseEventJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseEvent;
import com.crime_report.shared.config.KafkaConfig;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@Component
@Profile("!test")
public class CaseEventOutboxRelay {

	private static final Logger log = LoggerFactory.getLogger(CaseEventOutboxRelay.class);
	private static final int BATCH_SIZE = 50;
	private static final long SEND_TIMEOUT_SECONDS = 5;

	private final CaseEventJdbcRepository caseEventRepository;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final KafkaTemplate<Object, Object> kafkaTemplate;
	private final JsonMapper jsonMapper;

	public CaseEventOutboxRelay(
			CaseEventJdbcRepository caseEventRepository,
			ReportCaseJdbcRepository reportCaseRepository,
			KafkaTemplate<Object, Object> kafkaTemplate,
			JsonMapper jsonMapper) {
		this.caseEventRepository = caseEventRepository;
		this.reportCaseRepository = reportCaseRepository;
		this.kafkaTemplate = kafkaTemplate;
		this.jsonMapper = jsonMapper;
	}

	@Scheduled(fixedDelay = 1000)
	public void relayUnpublishedEvents() {
		try {
			List<CaseEvent> unpublished = caseEventRepository.findUnpublished(BATCH_SIZE);
			for (CaseEvent event : unpublished) {
				relayOne(event);
			}
		}
		catch (Exception ex) {
			log.error("Outbox relay cycle aborted; a batch fetch failed (possible unmappable row blocking the queue)", ex);
		}
	}

	private void relayOne(CaseEvent event) {
		try {
			String envelope = buildEnvelope(event);
			kafkaTemplate
					.send(KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC, event.caseId().toString(), envelope)
					.get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
			caseEventRepository.markPublished(event.id(), Instant.now());
		}
		catch (Exception ex) {
			log.warn("Failed to relay case event {}; will retry next cycle", event.id(), ex);
		}
	}

	private String buildEnvelope(CaseEvent event) {
		var payloadNode = jsonMapper.readTree(event.payloadJson());
		ObjectNode envelope = jsonMapper.createObjectNode();
		envelope.put("id", event.id().toString());
		envelope.put("caseId", event.caseId().toString());
		envelope.put("eventType", event.eventType().name());
		envelope.set("payload", payloadNode);
		envelope.put("createdAt", event.createdAt().toString());
		envelope.put("visibility", event.visibility().name());
		envelope.put("visibleToCaseTeam", event.visibleToCaseTeam());
		if (event.actorUnitId() != null) {
			envelope.put("actorUnitId", event.actorUnitId().toString());
		}
		reportCaseRepository.findById(event.caseId()).ifPresent(reportCase -> {
			envelope.put("provinceCode", reportCase.provinceCode());
			if (reportCase.wardCode() != null) {
				envelope.put("wardCode", reportCase.wardCode());
			}
		});
		return jsonMapper.writeValueAsString(envelope);
	}
}
