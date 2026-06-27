package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.business.command.CaseEventCommand;
import com.crime_report.modules.reportCase.docEntities.repository.CaseEventJdbcRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class CaseEventService {

	private final CaseEventJdbcRepository eventRepository;

	public CaseEventService(CaseEventJdbcRepository eventRepository) {
		this.eventRepository = eventRepository;
	}

	public void recordEvent(CaseEventCommand command) {
		eventRepository.insert(
				UUID.randomUUID(),
				command.caseId(),
				command.eventType(),
				command.actorKind(),
				command.actorUserId(),
				command.actorUnitId(),
				command.actorKind().name(),
				command.actorLabel(),
				command.source(),
				command.severity(),
				command.summary(),
				CaseActivityPayloadMapper.toJson(command.payload()),
				CaseActivityPayloadMapper.toJson(command.previousState()),
				CaseActivityPayloadMapper.toJson(command.newState()),
				command.visibility(),
				command.visibleToCaseTeam(),
				command.createdAt());
	}
}
