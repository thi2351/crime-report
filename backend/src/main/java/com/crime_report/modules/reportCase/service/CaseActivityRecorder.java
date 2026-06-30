package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.auth.docEntities.repository.UserJpaRepository;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.reportCase.docEntities.repository.CaseEventJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseActivityActorKind;
import com.crime_report.modules.reportCase.domain.CaseActivityEventType;
import com.crime_report.modules.reportCase.domain.CaseActivitySubjectType;
import com.crime_report.modules.reportCase.domain.CaseActivityVisibility;
import com.crime_report.modules.reportCase.domain.CaseAssignmentRole;
import com.crime_report.modules.reportCase.domain.CaseEventSeverity;
import com.crime_report.modules.reportCase.domain.CaseEventSource;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.PublicCaseStatus;
import com.crime_report.modules.reportCase.domain.PublicStatusMapper;
import com.crime_report.modules.reportCase.domain.QueueReason;
import com.crime_report.modules.reportCase.domain.RoutingType;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class CaseActivityRecorder {

	private static final String CITIZEN_LABEL = "Người báo tin";
	private static final String SYSTEM_LABEL = "Hệ thống";

	private final CaseEventJdbcRepository eventRepository;
	private final UserJpaRepository userRepository;
	private final PoliceUnitJdbcRepository policeUnitRepository;

	public CaseActivityRecorder(
			CaseEventJdbcRepository eventRepository,
			UserJpaRepository userRepository,
			PoliceUnitJdbcRepository policeUnitRepository) {
		this.eventRepository = eventRepository;
		this.userRepository = userRepository;
		this.policeUnitRepository = policeUnitRepository;
	}

	public void recordCaseSubmitted(UUID caseId, UUID citizenId, Instant occurredAt) {
		record(
				caseId,
				CaseActivityEventType.CASE_SUBMITTED,
				CaseActivityActorKind.CITIZEN,
				citizenId,
				null,
				CITIZEN_LABEL,
				payload("toStatus", InternalCaseStatus.NEW.name()),
				null,
				Map.of("status", InternalCaseStatus.NEW.name()),
				CaseActivityVisibility.PUBLIC,
				occurredAt);
		recordStatusChanged(
				caseId,
				citizenId,
				CaseActivityActorKind.CITIZEN,
				CITIZEN_LABEL,
				null,
				InternalCaseStatus.NEW,
				null,
				occurredAt);
	}

	public void recordStatusChanged(
			UUID caseId,
			UUID actorUserId,
			CaseActivityActorKind actorKind,
			String actorLabel,
			InternalCaseStatus from,
			InternalCaseStatus to,
			String reason,
			Instant occurredAt) {
		Map<String, Object> payload = new LinkedHashMap<>();
		if (from != null) {
			payload.put("fromStatus", from.name());
		}
		payload.put("toStatus", to.name());
		if (reason != null && !reason.isBlank()) {
			payload.put("reason", reason);
		}
		Map<String, Object> previousState = from != null ? Map.of("status", from.name()) : null;
		Map<String, Object> newState = Map.of("status", to.name());
		record(
				caseId,
				CaseActivityEventType.STATUS_CHANGED,
				actorKind,
				actorUserId,
				null,
				actorLabel,
				payload,
				previousState,
				newState,
				visibilityForStatusChange(from, to),
				occurredAt);
	}

	public void recordCaseOpened(UUID caseId, CurrentUser officer, Instant occurredAt) {
		String actorLabel = officer.username();
		record(
				caseId,
				CaseActivityEventType.CASE_OPENED,
				CaseActivityActorKind.OFFICER,
				officer.id(),
				null,
				actorLabel,
				payload("fromStatus", InternalCaseStatus.NEW.name(), "toStatus", InternalCaseStatus.VERIFYING.name()),
				Map.of("status", InternalCaseStatus.NEW.name()),
				Map.of("status", InternalCaseStatus.VERIFYING.name()),
				CaseActivityVisibility.INTERNAL,
				occurredAt);
		recordStatusChanged(
				caseId,
				officer.id(),
				CaseActivityActorKind.OFFICER,
				actorLabel,
				InternalCaseStatus.NEW,
				InternalCaseStatus.VERIFYING,
				"Opened for verification",
				occurredAt);
	}

	public void recordStatusChangedByOfficer(
			UUID caseId,
			CurrentUser officer,
			InternalCaseStatus from,
			InternalCaseStatus to,
			String reason,
			Instant occurredAt) {
		recordStatusChanged(
				caseId,
				officer.id(),
				CaseActivityActorKind.OFFICER,
				officer.username(),
				from,
				to,
				reason,
				occurredAt);
	}

	public void recordInvestigationHandoff(
			UUID caseId,
			CurrentUser officer,
			UUID targetUnitId,
			String reason,
			Instant occurredAt) {
		String unitName = unitName(targetUnitId);
		Map<String, Object> payload = CaseActivityPayloadMapper.withTransferDetail(
				new LinkedHashMap<>(), null, unitName, null);
		if (reason != null && !reason.isBlank()) {
			payload.put("reason", reason);
		}
		record(
				caseId,
				CaseActivityEventType.INVESTIGATION_HANDOFF,
				CaseActivityActorKind.OFFICER,
				officer.id(),
				targetUnitId,
				officer.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordCaseQueued(
			UUID caseId,
			UUID unitId,
			QueueReason queueReason,
			Instant occurredAt) {
		String unitName = unitId != null ? unitName(unitId) : null;
		Map<String, Object> payload = new LinkedHashMap<>();
		if (unitId != null) {
			payload.put("targetUnitId", unitId.toString());
		}
		if (unitName != null) {
			payload.put("targetUnitName", unitName);
		}
		payload.put("queueReason", queueReason.name());
		record(
				caseId,
				CaseActivityEventType.CASE_QUEUED,
				CaseActivityActorKind.SYSTEM,
				null,
				unitId,
				SYSTEM_LABEL,
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordCaseClaimed(UUID caseId, CurrentUser officer, UUID unitId, Instant occurredAt) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("userId", officer.id().toString());
		if (unitId != null) {
			payload.put("unitId", unitId.toString());
			String unitName = unitName(unitId);
			if (unitName != null) {
				payload.put("unitName", unitName);
			}
		}
		payload.put("role", CaseAssignmentRole.PRIMARY.name());
		payload.put("addedByUserId", officer.id().toString());
		record(
				caseId,
				CaseActivityEventType.CASE_CLAIMED,
				CaseActivityActorKind.OFFICER,
				officer.id(),
				unitId,
				officer.username(),
				payload,
				Map.of("status", InternalCaseStatus.NEW.name()),
				Map.of("status", InternalCaseStatus.VERIFYING.name()),
				CaseActivityVisibility.INTERNAL,
				occurredAt);
		recordStatusChangedByOfficer(
				caseId,
				officer,
				InternalCaseStatus.NEW,
				InternalCaseStatus.VERIFYING,
				null,
				occurredAt);
	}

	public void recordStaffAdded(UUID caseId, CurrentUser commander, UUID staffUserId, Instant occurredAt) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("userId", staffUserId.toString());
		payload.put("role", CaseAssignmentRole.SUPPORTING.name());
		payload.put("addedByUserId", commander.id().toString());
		record(
				caseId,
				CaseActivityEventType.STAFF_ADDED,
				CaseActivityActorKind.OFFICER,
				commander.id(),
				null,
				commander.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordStaffRemoved(UUID caseId, CurrentUser commander, UUID staffUserId, Instant occurredAt) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("userId", staffUserId.toString());
		payload.put("role", CaseAssignmentRole.SUPPORTING.name());
		payload.put("addedByUserId", commander.id().toString());
		record(
				caseId,
				CaseActivityEventType.STAFF_REMOVED,
				CaseActivityActorKind.OFFICER,
				commander.id(),
				null,
				commander.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordCommanderPrimaryAssigned(
			UUID caseId,
			CurrentUser commander,
			UUID officerId,
			Instant occurredAt) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("userId", officerId.toString());
		payload.put("role", CaseAssignmentRole.PRIMARY.name());
		payload.put("addedByUserId", commander.id().toString());
		record(
				caseId,
				CaseActivityEventType.STAFF_ADDED,
				CaseActivityActorKind.OFFICER,
				commander.id(),
				null,
				commander.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordPrimaryReassigned(
			UUID caseId,
			CurrentUser commander,
			UUID previousOfficerId,
			UUID newOfficerId,
			Instant occurredAt) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("userId", newOfficerId.toString());
		payload.put("previousOfficerId", previousOfficerId.toString());
		payload.put("role", CaseAssignmentRole.PRIMARY.name());
		payload.put("addedByUserId", commander.id().toString());
		record(
				caseId,
				CaseActivityEventType.PRIMARY_REASSIGNED,
				CaseActivityActorKind.OFFICER,
				commander.id(),
				null,
				commander.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordRoutingRequested(
			UUID caseId,
			CurrentUser initiator,
			RoutingType routingType,
			UUID fromUnitId,
			UUID toUnitId,
			String reason,
			Instant occurredAt) {
		Map<String, Object> payload = transferPayload(fromUnitId, toUnitId, unitName(fromUnitId), unitName(toUnitId), null, null);
		payload.put("routingType", routingType.name());
		payload.put("reason", reason);
		record(
				caseId,
				CaseActivityEventType.ROUTING_REQUESTED,
				CaseActivityActorKind.OFFICER,
				initiator.id(),
				fromUnitId,
				initiator.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordUnitTransferred(
			UUID caseId,
			CurrentUser approver,
			UUID sourceUnitId,
			UUID targetUnitId,
			UUID receivingUnitId,
			String reason,
			Instant occurredAt) {
		Map<String, Object> payload = new LinkedHashMap<>();
		if (sourceUnitId != null) {
			payload.put("sourceUnitId", sourceUnitId.toString());
		}
		if (targetUnitId != null) {
			payload.put("targetUnitId", targetUnitId.toString());
		}
		if (receivingUnitId != null) {
			payload.put("receivingUnitId", receivingUnitId.toString());
			String receivingUnitName = unitName(receivingUnitId);
			if (receivingUnitName != null) {
				payload.put("receivingUnitName", receivingUnitName);
			}
		}
		payload.put("approvedByUserId", approver.id().toString());
		if (reason != null && !reason.isBlank()) {
			payload.put("reason", reason);
		}
		payload = CaseActivityPayloadMapper.withTransferDetail(
				payload,
				unitName(sourceUnitId),
				unitName(targetUnitId),
				null);
		record(
				caseId,
				CaseActivityEventType.UNIT_TRANSFERRED,
				CaseActivityActorKind.OFFICER,
				approver.id(),
				targetUnitId,
				approver.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordRoutingAccepted(
			UUID caseId,
			CurrentUser resolver,
			RoutingType routingType,
			UUID fromUnitId,
			UUID toUnitId,
			UUID targetOfficerId,
			Instant occurredAt) {
		Map<String, Object> payload = transferPayload(
				fromUnitId,
				toUnitId,
				unitName(fromUnitId),
				unitName(toUnitId),
				targetOfficerId,
				username(targetOfficerId));
		payload.put("routingType", routingType.name());
		record(
				caseId,
				CaseActivityEventType.ROUTING_ACCEPTED,
				CaseActivityActorKind.OFFICER,
				resolver.id(),
				toUnitId,
				resolver.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordRoutingRejected(
			UUID caseId,
			CurrentUser resolver,
			RoutingType routingType,
			UUID fromUnitId,
			UUID toUnitId,
			String reason,
			Instant occurredAt) {
		Map<String, Object> payload = transferPayload(fromUnitId, toUnitId, unitName(fromUnitId), unitName(toUnitId), null, null);
		payload.put("routingType", routingType.name());
		if (reason != null && !reason.isBlank()) {
			payload.put("reason", reason);
		}
		record(
				caseId,
				CaseActivityEventType.ROUTING_REJECTED,
				CaseActivityActorKind.OFFICER,
				resolver.id(),
				fromUnitId,
				resolver.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordEvidenceAdded(
			UUID caseId,
			UUID actorUserId,
			CaseActivityActorKind actorKind,
			String actorLabel,
			String fileName,
			String uploaderType,
			boolean visibleToCitizen,
			Instant occurredAt) {
		Map<String, Object> payload = CaseActivityPayloadMapper.withSubjectDetail(
				new LinkedHashMap<>(), CaseActivitySubjectType.EVIDENCE, fileName);
		payload.put("evidenceFileName", fileName);
		payload.put("uploaderType", uploaderType);
		payload.put("visibleToCitizen", visibleToCitizen);
		record(
				caseId,
				CaseActivityEventType.EVIDENCE_ADDED,
				actorKind,
				actorUserId,
				null,
				actorLabel,
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordEvidenceAddedByOfficer(
			UUID caseId,
			CurrentUser officer,
			String fileName,
			String uploaderType,
			boolean visibleToCitizen,
			Instant occurredAt) {
		recordEvidenceAdded(
				caseId,
				officer.id(),
				CaseActivityActorKind.OFFICER,
				officer.username(),
				fileName,
				uploaderType,
				visibleToCitizen,
				occurredAt);
	}

	public void recordEvidenceAddedByCitizen(
			UUID caseId,
			UUID citizenId,
			String fileName,
			boolean visibleToCitizen,
			Instant occurredAt) {
		recordEvidenceAdded(
				caseId,
				citizenId,
				CaseActivityActorKind.CITIZEN,
				CITIZEN_LABEL,
				fileName,
				"CITIZEN",
				visibleToCitizen,
				occurredAt);
	}

	public void recordNoteUpdated(
			UUID caseId,
			CurrentUser actor,
			UUID noteId,
			int fromVersion,
			int toVersion,
			Instant occurredAt) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("noteId", noteId.toString());
		payload.put("fromVersion", fromVersion);
		payload.put("toVersion", toVersion);
		record(
				caseId,
				CaseActivityEventType.NOTE_UPDATED,
				CaseActivityActorKind.OFFICER,
				actor.id(),
				null,
				actor.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordCaseClosed(
			UUID caseId,
			CurrentUser actor,
			InternalCaseStatus closureType,
			int closureSequence,
			String descriptionSummary,
			boolean hasFile,
			Instant occurredAt) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("closureType", closureType.name());
		payload.put("closureSequence", closureSequence);
		payload.put("hasFile", hasFile);
		if (descriptionSummary != null && !descriptionSummary.isBlank()) {
			payload.put("descriptionSummary", descriptionSummary);
		}
		record(
				caseId,
				CaseActivityEventType.CASE_CLOSED,
				CaseActivityActorKind.OFFICER,
				actor.id(),
				null,
				actor.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	public void recordFieldUpdated(
			UUID caseId,
			CurrentUser actor,
			CaseActivitySubjectType subjectType,
			String subjectLabel,
			Instant occurredAt) {
		Map<String, Object> payload = CaseActivityPayloadMapper.withSubjectDetail(
				new LinkedHashMap<>(), subjectType, subjectLabel);
		record(
				caseId,
				CaseActivityEventType.CASE_FIELD_UPDATED,
				CaseActivityActorKind.OFFICER,
				actor.id(),
				null,
				actor.username(),
				payload,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				occurredAt);
	}

	private Map<String, Object> transferPayload(
			UUID fromUnitId,
			UUID toUnitId,
			String fromUnitName,
			String toUnitName,
			UUID targetOfficerId,
			String targetOfficerUsername) {
		Map<String, Object> payload = new LinkedHashMap<>();
		if (fromUnitId != null) {
			payload.put("fromUnitId", fromUnitId.toString());
		}
		if (toUnitId != null) {
			payload.put("toUnitId", toUnitId.toString());
		}
		return CaseActivityPayloadMapper.withTransferDetail(
				payload, fromUnitName, toUnitName, targetOfficerUsername);
	}

	private String unitName(UUID unitId) {
		if (unitId == null) {
			return null;
		}
		return policeUnitRepository.findById(unitId).map(u -> u.name()).orElse(null);
	}

	private String username(UUID userId) {
		if (userId == null) {
			return null;
		}
		return userRepository.findUsernameById(userId).orElse(null);
	}

	private void record(
			UUID caseId,
			CaseActivityEventType eventType,
			CaseActivityActorKind actorKind,
			UUID actorUserId,
			UUID actorUnitId,
			String actorLabel,
			Map<String, Object> payload,
			Map<String, Object> previousState,
			Map<String, Object> newState,
			CaseActivityVisibility visibility,
			Instant occurredAt) {
		CaseEventSource source = actorKind == CaseActivityActorKind.SYSTEM
				? CaseEventSource.SYSTEM
				: CaseEventSource.WEB_APP;
		eventRepository.insert(
				UUID.randomUUID(),
				caseId,
				eventType,
				actorKind,
				actorUserId,
				actorUnitId,
				actorKind.name(),
				actorLabel,
				source,
				CaseEventSeverity.INFO,
				eventType.name(),
				CaseActivityPayloadMapper.toJson(payload),
				CaseActivityPayloadMapper.toJson(previousState),
				CaseActivityPayloadMapper.toJson(newState),
				visibility,
				true,
				occurredAt);
	}

	private static CaseActivityVisibility visibilityForStatusChange(InternalCaseStatus from, InternalCaseStatus to) {
		if (from == null && to == InternalCaseStatus.NEW) {
			return CaseActivityVisibility.PUBLIC;
		}
		if (from == null) {
			return CaseActivityVisibility.PUBLIC;
		}
		if (from == InternalCaseStatus.VERIFYING && to == InternalCaseStatus.WAITING_FOR_TRANSFER) {
			return CaseActivityVisibility.INTERNAL;
		}
		if (from == InternalCaseStatus.WAITING_FOR_TRANSFER && to == InternalCaseStatus.VERIFYING) {
			return CaseActivityVisibility.INTERNAL;
		}
		PublicCaseStatus publicFrom = PublicStatusMapper.toPublic(from);
		PublicCaseStatus publicTo = PublicStatusMapper.toPublic(to);
		return publicFrom == publicTo
				? CaseActivityVisibility.INTERNAL
				: CaseActivityVisibility.PUBLIC;
	}

	private static Map<String, Object> payload(String key, String value) {
		return Map.of(key, value);
	}

	private static Map<String, Object> payload(String k1, String v1, String k2, String v2) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put(k1, v1);
		map.put(k2, v2);
		return map;
	}
}
