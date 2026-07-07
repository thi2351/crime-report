package com.crime_report.modules.reportCase.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.crime_report.modules.dispatch.docentities.repository.DutyShiftJdbcRepository;
import com.crime_report.modules.dispatch.domain.DutyShiftRow;
import com.crime_report.modules.reportCase.docEntities.repository.UnitNotificationJdbcRepository;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UnitNotificationConsumerTest {

	private static final UUID UNIT_ID = UUID.randomUUID();
	private static final UUID CASE_ID = UUID.randomUUID();
	private static final UUID EVENT_ID = UUID.randomUUID();

	@Mock
	private DutyShiftJdbcRepository dutyShiftRepository;

	@Mock
	private UnitNotificationJdbcRepository unitNotificationRepository;

	private UnitNotificationConsumer consumer;

	@BeforeEach
	void setUp() {
		consumer = new UnitNotificationConsumer(
				dutyShiftRepository, unitNotificationRepository, JsonMapper.builder().build());
	}

	@Test
	void nonNotifiableEventTypeIsSkipped() {
		String message = envelope("STATUS_CHANGED", UNIT_ID.toString());

		consumer.onMessage(message);

		verifyNoInteractions(dutyShiftRepository, unitNotificationRepository);
	}

	@Test
	void notifiableEventWithNoActorUnitIdIsSkipped() {
		String message = envelope("ROUTING_ACCEPTED", null);

		consumer.onMessage(message);

		verifyNoInteractions(dutyShiftRepository, unitNotificationRepository);
	}

	@Test
	void notifiableEventNotifiesEveryOnDutyOfficer() {
		String message = envelope("ROUTING_ACCEPTED", UNIT_ID.toString());
		var officer1 = dutyShift(UUID.randomUUID());
		var officer2 = dutyShift(UUID.randomUUID());
		when(dutyShiftRepository.listActiveAtUnit(eq(UNIT_ID), any(Instant.class)))
				.thenReturn(List.of(officer1, officer2));

		consumer.onMessage(message);

		verify(unitNotificationRepository).insertIfAbsent(
				any(), eq(UNIT_ID), eq(officer1.userId()), eq(CASE_ID), eq(EVENT_ID), eq("ROUTING_ACCEPTED"), any());
		verify(unitNotificationRepository).insertIfAbsent(
				any(), eq(UNIT_ID), eq(officer2.userId()), eq(CASE_ID), eq(EVENT_ID), eq("ROUTING_ACCEPTED"), any());
		verify(unitNotificationRepository, times(2)).insertIfAbsent(any(), any(), any(), any(), any(), any(), any());
	}

	@Test
	void repositoryExceptionPropagatesOutOfListener() {
		String message = envelope("INVESTIGATION_HANDOFF", UNIT_ID.toString());
		when(dutyShiftRepository.listActiveAtUnit(eq(UNIT_ID), any(Instant.class)))
				.thenThrow(new RuntimeException("db unavailable"));

		try {
			consumer.onMessage(message);
			throw new AssertionError("expected exception to propagate");
		}
		catch (RuntimeException expected) {
			// propagation confirmed — the container-level error handler is responsible for retry/DLT
		}

		verify(unitNotificationRepository, never()).insertIfAbsent(any(), any(), any(), any(), any(), any(), any());
	}

	private static DutyShiftRow dutyShift(UUID userId) {
		return new DutyShiftRow(
				UUID.randomUUID(),
				userId,
				"Officer",
				UNIT_ID,
				"DUTY_OFFICER",
				"12",
				"7948",
				Instant.now().minusSeconds(3600),
				Instant.now().plusSeconds(3600),
				0,
				true);
	}

	private static String envelope(String eventType, String actorUnitId) {
		var mapper = JsonMapper.builder().build();
		var node = mapper.createObjectNode();
		node.put("id", EVENT_ID.toString());
		node.put("caseId", CASE_ID.toString());
		node.put("eventType", eventType);
		node.set("payload", mapper.createObjectNode());
		node.put("createdAt", Instant.now().toString());
		if (actorUnitId != null) {
			node.put("actorUnitId", actorUnitId);
		}
		return mapper.writeValueAsString(node);
	}
}
