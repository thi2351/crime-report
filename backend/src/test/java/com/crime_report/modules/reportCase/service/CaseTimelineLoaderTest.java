package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.domain.CaseStatusHistoryRow;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.PublicCaseStatus;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.webModels.InternalStatusHistoryEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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
	private CaseStatusHistoryLoader historyLoader;

	@InjectMocks
	private CaseTimelineLoader loader;

	@Test
	void mapsHistoryToPublicTimeline() {
		UUID caseId = UUID.randomUUID();
		Instant receivedAt = Instant.parse("2026-01-01T08:00:00Z");
		Instant reviewAt = Instant.parse("2026-01-02T09:00:00Z");

		when(historyLoader.loadByCaseId(caseId)).thenReturn(List.of(
				new CaseStatusHistoryRow(UUID.randomUUID(), caseId, null, "NEW", null, receivedAt),
				new CaseStatusHistoryRow(UUID.randomUUID(), caseId, "NEW", "VERIFYING", null, reviewAt)));

		var caseRow = sampleCase(caseId, InternalCaseStatus.VERIFYING, reviewAt);
		var timeline = loader.loadPublicTimeline(caseRow);

		assertThat(timeline).hasSize(2);
		assertThat(timeline.get(0).publicStatus()).isEqualTo(PublicCaseStatus.RECEIVED);
		assertThat(timeline.get(1).publicStatus()).isEqualTo(PublicCaseStatus.UNDER_REVIEW);
		assertThat(timeline.get(1).changedAt()).isEqualTo(reviewAt);
	}

	@Test
	void publicTimelineFallsBackToCurrentStatusWhenHistoryMissing() {
		UUID caseId = UUID.randomUUID();
		Instant reportedAt = Instant.parse("2026-01-01T08:00:00Z");
		when(historyLoader.loadByCaseId(caseId)).thenReturn(List.of());

		var caseRow = sampleCase(caseId, InternalCaseStatus.NEW, reportedAt);
		var timeline = loader.loadPublicTimeline(caseRow);

		assertThat(timeline).hasSize(1);
		assertThat(timeline.get(0).publicStatus()).isEqualTo(PublicCaseStatus.RECEIVED);
		assertThat(timeline.get(0).changedAt()).isEqualTo(reportedAt);
	}

	@Test
	void mapsHistoryToInternalTimeline() {
		UUID caseId = UUID.randomUUID();
		Instant receivedAt = Instant.parse("2026-01-01T08:00:00Z");
		Instant reviewAt = Instant.parse("2026-01-02T09:00:00Z");

		when(historyLoader.loadByCaseId(caseId)).thenReturn(List.of(
				new CaseStatusHistoryRow(UUID.randomUUID(), caseId, null, "NEW", null, receivedAt),
				new CaseStatusHistoryRow(
						UUID.randomUUID(), caseId, "NEW", "VERIFYING", "Start review", reviewAt)));

		var caseRow = sampleCase(caseId, InternalCaseStatus.VERIFYING, reviewAt);
		var timeline = loader.loadInternalTimeline(caseRow);

		assertThat(timeline).containsExactly(
				new InternalStatusHistoryEntry(null, "NEW", null, receivedAt),
				new InternalStatusHistoryEntry("NEW", "VERIFYING", "Start review", reviewAt));
	}

	@Test
	void internalTimelineFallsBackToCurrentStatusWhenHistoryMissing() {
		UUID caseId = UUID.randomUUID();
		Instant reportedAt = Instant.parse("2026-01-01T08:00:00Z");
		when(historyLoader.loadByCaseId(caseId)).thenReturn(List.of());

		var caseRow = sampleCase(caseId, InternalCaseStatus.NEW, reportedAt);
		var timeline = loader.loadInternalTimeline(caseRow);

		assertThat(timeline).containsExactly(
				new InternalStatusHistoryEntry(null, InternalCaseStatus.NEW.name(), null, reportedAt));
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
			1,
			reportedAt);
	}
}
