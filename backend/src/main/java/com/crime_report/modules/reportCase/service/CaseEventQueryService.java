package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.docEntities.repository.CaseEventJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseEvent;
import com.crime_report.modules.reportCase.service.caseevent.CaseEventViewMapperRegistry;
import com.crime_report.modules.reportCase.webModels.CaseEventView;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class CaseEventQueryService {

	private final CaseEventJdbcRepository eventRepository;
	private final CaseEventViewMapperRegistry mapperRegistry;

	public CaseEventQueryService(
			CaseEventJdbcRepository eventRepository,
			CaseEventViewMapperRegistry mapperRegistry) {
		this.eventRepository = eventRepository;
		this.mapperRegistry = mapperRegistry;
	}

	public List<CaseEvent> loadEventsByCaseId(UUID caseId) {
		return eventRepository.findByCaseIdOrderByCreatedAtAsc(caseId);
	}

	public List<CaseEventView> getCaseTimeline(UUID caseId) {
		return eventRepository.findByCaseIdOrderByCreatedAtAsc(caseId).stream()
				.filter(CaseEvent::visibleToCaseTeam)
				.map(this::toView)
				.toList();
	}

	public CaseEventView toView(CaseEvent event) {
		return mapperRegistry.getMapper(event.eventType().name()).toView(event);
	}
}
