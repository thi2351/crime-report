package com.crime_report.modules.reportCase.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import com.crime_report.modules.reportCase.docEntities.repository.CaseEventJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseActivityActorKind;
import com.crime_report.modules.reportCase.domain.CaseActivityEventType;
import com.crime_report.modules.reportCase.domain.CaseActivityVisibility;
import com.crime_report.modules.reportCase.domain.CaseEvent;
import com.crime_report.modules.reportCase.domain.CaseEventSeverity;
import com.crime_report.modules.reportCase.domain.CaseEventSource;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.shared.config.KafkaConfig;
import java.util.Optional;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaseEventOutboxRelayTest {

	@Mock
	private CaseEventJdbcRepository caseEventRepository;

	@Mock
	private ReportCaseJdbcRepository reportCaseRepository;

	@Mock
	private KafkaTemplate<Object, Object> kafkaTemplate;

	private CaseEventOutboxRelay relay;

	@BeforeEach
	void setUp() {
		relay = new CaseEventOutboxRelay(
				caseEventRepository, reportCaseRepository, kafkaTemplate, JsonMapper.builder().build());
	}

	@Test
	void successfulPublishMarksRowPublished() {
		var event = event("{\"foo\":\"bar\"}");
		when(caseEventRepository.findUnpublished(anyInt())).thenReturn(List.of(event));
		when(kafkaTemplate.send(eq(KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC), eq(event.caseId().toString()), any()))
				.thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

		relay.relayUnpublishedEvents();

		verify(caseEventRepository).markPublished(eq(event.id()), any(Instant.class));
	}

	@Test
	void failedSendLeavesRowUnpublished() {
		var event = event("{}");
		when(caseEventRepository.findUnpublished(anyInt())).thenReturn(List.of(event));
		when(kafkaTemplate.send(eq(KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC), eq(event.caseId().toString()), any()))
				.thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker unreachable")));

		relay.relayUnpublishedEvents();

		verify(caseEventRepository, never()).markPublished(any(), any());
	}

	@Test
	void batchSizeIsPassedToRepository() {
		when(caseEventRepository.findUnpublished(anyInt())).thenReturn(List.of());

		relay.relayUnpublishedEvents();

		verify(caseEventRepository).findUnpublished(50);
	}

	@Test
	void envelopeContainsExpectedFieldsWithNestedPayload() {
		var event = event("{\"weapon\":true}");
		when(caseEventRepository.findUnpublished(anyInt())).thenReturn(List.of(event));
		when(kafkaTemplate.send(eq(KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC), eq(event.caseId().toString()), any()))
				.thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

		ArgumentCaptor<Object> envelopeCaptor = ArgumentCaptor.forClass(Object.class);
		relay.relayUnpublishedEvents();
		verify(kafkaTemplate).send(eq(KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC), eq(event.caseId().toString()), envelopeCaptor.capture());

		JsonMapper mapper = JsonMapper.builder().build();
		var envelope = mapper.readTree((String) envelopeCaptor.getValue());
		assertThat(envelope.path("id").asString()).isEqualTo(event.id().toString());
		assertThat(envelope.path("caseId").asString()).isEqualTo(event.caseId().toString());
		assertThat(envelope.path("eventType").asString()).isEqualTo("STATUS_CHANGED");
		assertThat(envelope.path("createdAt").asString()).isEqualTo(event.createdAt().toString());
		assertThat(envelope.path("visibility").asString()).isEqualTo("INTERNAL");
		assertThat(envelope.path("visibleToCaseTeam").asBoolean()).isTrue();
		assertThat(envelope.path("payload").isObject()).isTrue();
		assertThat(envelope.path("payload").path("weapon").asBoolean()).isTrue();
	}

	@Test
	void batchWithMalformedPayloadStillPublishesHealthyRow() {
		var malformed = event("{not-valid-json");
		var healthy = event("{\"foo\":\"bar\"}");
		when(caseEventRepository.findUnpublished(anyInt())).thenReturn(List.of(malformed, healthy));
		when(kafkaTemplate.send(eq(KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC), eq(healthy.caseId().toString()), any()))
				.thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

		relay.relayUnpublishedEvents();

		verify(caseEventRepository, never()).markPublished(eq(malformed.id()), any());
		verify(caseEventRepository).markPublished(eq(healthy.id()), any(Instant.class));
	}

	@Test
	void envelopeIncludesProvinceAndWardCodeWhenCaseIsFound() {
		var event = event("{}");
		when(caseEventRepository.findUnpublished(anyInt())).thenReturn(List.of(event));
		when(kafkaTemplate.send(eq(KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC), eq(event.caseId().toString()), any()))
				.thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
		var reportCase = mock(ReportCaseRow.class);
		when(reportCase.provinceCode()).thenReturn("12");
		when(reportCase.wardCode()).thenReturn("7948");
		when(reportCaseRepository.findById(event.caseId())).thenReturn(Optional.of(reportCase));

		ArgumentCaptor<Object> envelopeCaptor = ArgumentCaptor.forClass(Object.class);
		relay.relayUnpublishedEvents();
		verify(kafkaTemplate).send(eq(KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC), eq(event.caseId().toString()), envelopeCaptor.capture());

		JsonMapper mapper = JsonMapper.builder().build();
		var envelope = mapper.readTree((String) envelopeCaptor.getValue());
		assertThat(envelope.path("provinceCode").asString()).isEqualTo("12");
		assertThat(envelope.path("wardCode").asString()).isEqualTo("7948");
	}

	@Test
	void envelopeOmitsProvinceAndWardCodeWhenCaseIsNotFound() {
		var event = event("{}");
		when(caseEventRepository.findUnpublished(anyInt())).thenReturn(List.of(event));
		when(kafkaTemplate.send(eq(KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC), eq(event.caseId().toString()), any()))
				.thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
		when(reportCaseRepository.findById(event.caseId())).thenReturn(Optional.empty());

		ArgumentCaptor<Object> envelopeCaptor = ArgumentCaptor.forClass(Object.class);
		relay.relayUnpublishedEvents();
		verify(kafkaTemplate).send(eq(KafkaConfig.CASE_LIFECYCLE_EVENTS_TOPIC), eq(event.caseId().toString()), envelopeCaptor.capture());

		JsonMapper mapper = JsonMapper.builder().build();
		var envelope = mapper.readTree((String) envelopeCaptor.getValue());
		assertThat(envelope.path("provinceCode").isMissingNode()).isTrue();
		assertThat(envelope.path("wardCode").isMissingNode()).isTrue();
	}

	private CaseEvent event(String payloadJson) {
		return new CaseEvent(
				UUID.randomUUID(),
				UUID.randomUUID(),
				CaseActivityEventType.STATUS_CHANGED,
				CaseActivityActorKind.OFFICER,
				null,
				null,
				null,
				"Cán bộ",
				CaseEventSource.SYSTEM,
				CaseEventSeverity.INFO,
				"summary",
				payloadJson,
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				true,
				Instant.now());
	}
}
