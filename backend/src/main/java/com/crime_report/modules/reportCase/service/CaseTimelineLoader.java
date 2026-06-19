package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.domain.CaseStatusHistoryRow;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.PublicCaseStatus;
import com.crime_report.modules.reportCase.domain.PublicStatusMapper;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.webModels.InternalStatusHistoryEntry;
import com.crime_report.modules.reportCase.webModels.PublicTimelineEntry;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class CaseTimelineLoader {

	private final CaseStatusHistoryLoader historyLoader;

	public CaseTimelineLoader(CaseStatusHistoryLoader historyLoader) {
		this.historyLoader = historyLoader;
	}

	public List<PublicTimelineEntry> loadPublicTimeline(ReportCaseRow caseRow) {
		List<CaseStatusHistoryRow> history = historyLoader.loadByCaseId(caseRow.id());
		if (history.isEmpty()) {
			return List.of(toPublicEntry(caseRow.internalStatus(), caseRow.reportedAt()));
		}
		return history.stream()
				.map(row -> toPublicEntry(InternalCaseStatus.valueOf(row.toStatus()), row.changedAt()))
				.toList();
	}

	public List<InternalStatusHistoryEntry> loadInternalTimeline(ReportCaseRow caseRow) {
		List<CaseStatusHistoryRow> history = historyLoader.loadByCaseId(caseRow.id());
		if (history.isEmpty()) {
			return List.of(new InternalStatusHistoryEntry(
					null, caseRow.status(), null, caseRow.reportedAt()));
		}
		return history.stream()
				.map(row -> new InternalStatusHistoryEntry(
						row.fromStatus(), row.toStatus(), row.reason(), row.changedAt()))
				.toList();
	}

	private static PublicTimelineEntry toPublicEntry(InternalCaseStatus internalStatus, Instant changedAt) {
		PublicCaseStatus publicStatus = PublicStatusMapper.toPublic(internalStatus);
		return new PublicTimelineEntry(publicStatus, PublicStatusMapper.publicMessage(publicStatus), changedAt);
	}
}
