package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.domain.CaseActivityActorKind;
import com.crime_report.modules.reportCase.domain.CaseActivityEventType;
import com.crime_report.modules.reportCase.domain.CaseActivityVisibility;
import com.crime_report.modules.reportCase.domain.CaseEvent;
import com.crime_report.modules.reportCase.domain.CaseEventSeverity;
import com.crime_report.modules.reportCase.domain.CaseEventSource;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.PublicCaseStatus;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.service.caseevent.CaseEventViewMapperRegistry;
import com.crime_report.modules.reportCase.service.caseevent.CaseSubmittedEventMapper;
import com.crime_report.modules.reportCase.service.caseevent.EvidenceAddedEventMapper;
import com.crime_report.modules.reportCase.service.caseevent.RoutingAcceptedEventMapper;
import com.crime_report.modules.reportCase.service.caseevent.StatusChangedEventMapper;
import com.crime_report.modules.reportCase.service.caseevent.UnknownCaseEventMapper;
import com.crime_report.modules.reportCase.webModels.CaseEventView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaseTimelineLoaderTest {

	@Mock
	private CaseEventQueryService caseEventQueryService;

	private CaseTimelineLoader loader;

	@BeforeEach
	void setUp() {
		loader = new CaseTimelineLoader(caseEventQueryService);
	}

	@Test
	void mapsPublicEventsToTimeline() {
		UUID caseId = UUID.randomUUID();
		Instant receivedAt = Instant.parse("2026-01-01T08:00:00Z");
		Instant reviewAt = Instant.parse("2026-01-02T09:00:00Z");

		when(caseEventQueryService.loadEventsByCaseId(caseId)).thenReturn(List.of(
				submittedEvent(caseId, receivedAt),
				statusEvent(caseId, null, InternalCaseStatus.NEW.name(), reviewAt, CaseActivityVisibility.INTERNAL)));

		var caseRow = sampleCase(caseId, InternalCaseStatus.VERIFYING, reviewAt);
		var timeline = loader.loadPublicTimeline(caseRow);

		assertThat(timeline).hasSize(1);
		assertThat(timeline.get(0).publicStatus()).isEqualTo(PublicCaseStatus.RECEIVED);
		assertThat(timeline.get(0).changedAt()).isEqualTo(receivedAt);
	}

	@Test
	void publicTimelineFallsBackToCurrentStatusWhenEventsMissing() {
		UUID caseId = UUID.randomUUID();
		Instant reportedAt = Instant.parse("2026-01-01T08:00:00Z");
		when(caseEventQueryService.loadEventsByCaseId(caseId)).thenReturn(List.of());

		var caseRow = sampleCase(caseId, InternalCaseStatus.NEW, reportedAt);
		var timeline = loader.loadPublicTimeline(caseRow);

		assertThat(timeline).hasSize(1);
		assertThat(timeline.get(0).publicStatus()).isEqualTo(PublicCaseStatus.RECEIVED);
		assertThat(timeline.get(0).changedAt()).isEqualTo(reportedAt);
	}

	@Test
	void mapsEventsToInternalActivityLog() {
		UUID caseId = UUID.randomUUID();
		Instant receivedAt = Instant.parse("2026-01-01T08:00:00Z");
		Instant reviewAt = Instant.parse("2026-01-02T09:00:00Z");

		CaseEvent statusEvent = statusEvent(
				caseId,
				InternalCaseStatus.NEW.name(),
				InternalCaseStatus.VERIFYING.name(),
				reviewAt,
				CaseActivityVisibility.INTERNAL);
		CaseEventView statusView = new CaseEventViewMapperRegistry(
				List.of(new StatusChangedEventMapper()),
				new UnknownCaseEventMapper())
				.getMapper(CaseActivityEventType.STATUS_CHANGED.name())
				.toView(statusEvent);
		CaseEventView submittedView = new CaseEventViewMapperRegistry(
				List.of(new CaseSubmittedEventMapper()),
				new UnknownCaseEventMapper())
				.getMapper(CaseActivityEventType.CASE_SUBMITTED.name())
				.toView(submittedEvent(caseId, receivedAt));

		when(caseEventQueryService.getCaseTimeline(caseId)).thenReturn(List.of(submittedView, statusView));

		var caseRow = sampleCase(caseId, InternalCaseStatus.VERIFYING, reviewAt);
		var log = loader.loadInternalActivityLog(caseRow);

		assertThat(log).hasSize(2);
		assertThat(log.get(0).actorName()).isEqualTo("Người báo tin");
		assertThat(log.get(1).title()).isEqualTo("Đổi trạng thái");
		assertThat(log.get(1).details()).anySatisfy(item ->
				assertThat(item.label()).isEqualTo("Sang"));
	}

	@Test
	void mapsTransferDetailThroughViewMapper() {
		UUID caseId = UUID.randomUUID();
		Instant occurredAt = Instant.parse("2026-01-03T10:00:00Z");
		CaseEvent event = new CaseEvent(
				UUID.randomUUID(),
				caseId,
				CaseActivityEventType.ROUTING_ACCEPTED,
				CaseActivityActorKind.OFFICER,
				UUID.randomUUID(),
				null,
				"OFFICER",
				"officer.ward524",
				CaseEventSource.WEB_APP,
				CaseEventSeverity.INFO,
				"officer.ward524 chấp nhận chuyển đơn vị → CAP Phường 524, phân công officer.demo",
				"""
				{"pattern":"TRANSFER","fromUnitName":"CAP Phường Bến Thành","toUnitName":"CAP Phường 524","targetOfficerUsername":"officer.demo","routingType":"TRANSFER"}
				""",
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				true,
				occurredAt);
		CaseEventView view = new RoutingAcceptedEventMapper().toView(event);
		when(caseEventQueryService.getCaseTimeline(caseId)).thenReturn(List.of(view));

		var log = loader.loadInternalActivityLog(sampleCase(caseId, InternalCaseStatus.VERIFYING, occurredAt));

		assertThat(log.get(0).details()).anySatisfy(item -> {
			assertThat(item.label()).isEqualTo("Từ đơn vị");
			assertThat(item.value()).isEqualTo("CAP Phường Bến Thành");
		});
		assertThat(log.get(0).details()).anySatisfy(item -> {
			assertThat(item.label()).isEqualTo("Đến đơn vị");
			assertThat(item.value()).isEqualTo("CAP Phường 524");
		});
	}

	@Test
	void mapsSubjectDetailThroughViewMapper() {
		UUID caseId = UUID.randomUUID();
		Instant occurredAt = Instant.parse("2026-01-04T11:00:00Z");
		CaseEvent event = new CaseEvent(
				UUID.randomUUID(),
				caseId,
				CaseActivityEventType.EVIDENCE_ADDED,
				CaseActivityActorKind.OFFICER,
				UUID.randomUUID(),
				null,
				"OFFICER",
				"officer.demo",
				CaseEventSource.WEB_APP,
				CaseEventSeverity.INFO,
				"officer.demo thêm bằng chứng mới",
				"""
				{"pattern":"SUBJECT","subjectType":"EVIDENCE","subjectLabel":"photo.jpg","evidenceFileName":"photo.jpg","uploaderType":"INTERNAL","visibleToCitizen":true}
				""",
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				true,
				occurredAt);
		CaseEventView view = new EvidenceAddedEventMapper().toView(event);
		when(caseEventQueryService.getCaseTimeline(caseId)).thenReturn(List.of(view));

		var log = loader.loadInternalActivityLog(sampleCase(caseId, InternalCaseStatus.VERIFYING, occurredAt));

		assertThat(log.get(0).title()).isEqualTo("Thêm bằng chứng");
		assertThat(log.get(0).details()).anySatisfy(item -> {
			assertThat(item.label()).isEqualTo("Tên tệp");
			assertThat(item.value()).isEqualTo("photo.jpg");
		});
	}

	@Test
	void fromStored_mapsLegacyEvidenceUploadedToEvidenceAdded() {
		assertThat(CaseActivityEventType.fromStored("EVIDENCE_UPLOADED"))
				.isEqualTo(CaseActivityEventType.EVIDENCE_ADDED);
	}

	@Test
	void internalActivityLogFallsBackToCurrentStatusWhenEventsMissing() {
		UUID caseId = UUID.randomUUID();
		Instant reportedAt = Instant.parse("2026-01-01T08:00:00Z");
		when(caseEventQueryService.getCaseTimeline(caseId)).thenReturn(List.of());

		var caseRow = sampleCase(caseId, InternalCaseStatus.NEW, reportedAt);
		var log = loader.loadInternalActivityLog(caseRow);

		assertThat(log).hasSize(1);
		assertThat(log.get(0).title()).isEqualTo("Đổi trạng thái");
		assertThat(log.get(0).actorName()).isEqualTo("Hệ thống");
	}

	private static CaseEvent submittedEvent(UUID caseId, Instant createdAt) {
		return new CaseEvent(
				UUID.randomUUID(),
				caseId,
				CaseActivityEventType.CASE_SUBMITTED,
				CaseActivityActorKind.CITIZEN,
				null,
				null,
				"CITIZEN",
				"Người báo tin",
				CaseEventSource.WEB_APP,
				CaseEventSeverity.INFO,
				"Gửi tin báo",
				"{\"toStatus\":\"NEW\"}",
				null,
				null,
				CaseActivityVisibility.PUBLIC,
				true,
				createdAt);
	}

	private static CaseEvent statusEvent(
			UUID caseId,
			String fromStatus,
			String toStatus,
			Instant createdAt,
			CaseActivityVisibility visibility) {
		String payload = fromStatus == null
				? "{\"toStatus\":\"" + toStatus + "\"}"
				: "{\"fromStatus\":\"" + fromStatus + "\",\"toStatus\":\"" + toStatus + "\"}";
		return new CaseEvent(
				UUID.randomUUID(),
				caseId,
				CaseActivityEventType.STATUS_CHANGED,
				CaseActivityActorKind.CITIZEN,
				null,
				null,
				"CITIZEN",
				"Người báo tin",
				CaseEventSource.WEB_APP,
				CaseEventSeverity.INFO,
				"Đổi trạng thái",
				payload,
				null,
				null,
				visibility,
				true,
				createdAt);
	}

	private static ReportCaseRow sampleCase(UUID caseId, InternalCaseStatus status, Instant reportedAt) {
		return new ReportCaseRow(
				caseId,
				"RC-TEST",
				UUID.randomUUID(),
				"desc",
				null,
				reportedAt,
				status.name(),
				false,
				false,
				false,
				null,
				null,
				null,
				null,
				null,
				null,
				null,
				null,
				null,
				null,
				1,
				reportedAt);
	}
}
