package com.crime_report.modules.reportCase.service;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.crime_report.modules.reportCase.docEntities.repository.CaseEventJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseEvent;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Pushes committed case events to live connections. Polling {@code case_events} rather than
 * broadcasting from the handler means a rolled-back change is never announced.
 */
@Component
@Profile("!test")
public class CaseEventOutboxRelay {

	private static final Logger log = LoggerFactory.getLogger(CaseEventOutboxRelay.class);
	private static final int BATCH_SIZE = 50;

	private final CaseEventJdbcRepository caseEventRepository;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final LiveNotificationBroadcaster broadcaster;
	private final JsonMapper jsonMapper;

	public CaseEventOutboxRelay(
			CaseEventJdbcRepository caseEventRepository,
			ReportCaseJdbcRepository reportCaseRepository,
			LiveNotificationBroadcaster broadcaster,
			JsonMapper jsonMapper) {
		this.caseEventRepository = caseEventRepository;
		this.reportCaseRepository = reportCaseRepository;
		this.broadcaster = broadcaster;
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
			ReportCaseRow reportCase = reportCaseRepository.findById(event.caseId()).orElse(null);
			String provinceCode = reportCase != null ? reportCase.provinceCode() : null;
			String wardCode = reportCase != null ? reportCase.wardCode() : null;
			broadcaster.broadcast(event, provinceCode, wardCode, buildEnvelope(event, provinceCode, wardCode));
			caseEventRepository.markPublished(event.id(), Instant.now());
		}
		catch (Exception ex) {
			log.warn("Failed to relay case event {}; will retry next cycle", event.id(), ex);
		}
	}

	private String buildEnvelope(CaseEvent event, String provinceCode, String wardCode) {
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
		if (provinceCode != null) {
			envelope.put("provinceCode", provinceCode);
		}
		if (wardCode != null) {
			envelope.put("wardCode", wardCode);
		}
		return jsonMapper.writeValueAsString(envelope);
	}
}
