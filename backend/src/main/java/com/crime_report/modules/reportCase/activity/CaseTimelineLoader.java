package com.crime_report.modules.reportCase.activity;

import com.crime_report.modules.reportCase.activity.CaseActivityEventType;
import com.crime_report.modules.reportCase.activity.CaseActivityVisibility;
import com.crime_report.modules.reportCase.activity.CaseEvent;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.PublicCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.PublicStatusMapper;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseRow;
import com.crime_report.modules.reportCase.activity.CaseEventView;
import com.crime_report.modules.reportCase.activity.PublicTimelineEntry;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class CaseTimelineLoader {

	private final CaseEventQueryService caseEventQueryService;

	public CaseTimelineLoader(CaseEventQueryService caseEventQueryService) {
		this.caseEventQueryService = caseEventQueryService;
	}

	public List<PublicTimelineEntry> loadPublicTimeline(ReportCaseRow caseRow) {
		List<CaseEvent> events = caseEventQueryService.loadEventsByCaseId(caseRow.id());
		if (events.isEmpty()) {
			return List.of(toPublicEntry(caseRow.internalStatus(), caseRow.reportedAt()));
		}

		List<PublicTimelineEntry> timeline = new ArrayList<>();
		PublicCaseStatus lastStatus = null;
		for (CaseEvent event : events) {
			if (event.visibility() != CaseActivityVisibility.PUBLIC) {
				continue;
			}
			PublicTimelineEntry entry = toPublicEntry(event);
			if (entry == null) {
				continue;
			}
			if (lastStatus != null && lastStatus == entry.publicStatus()) {
				continue;
			}
			timeline.add(entry);
			lastStatus = entry.publicStatus();
		}

		if (timeline.isEmpty()) {
			return List.of(toPublicEntry(caseRow.internalStatus(), caseRow.reportedAt()));
		}
		return timeline;
	}

	public List<CaseEventView> loadInternalActivityLog(ReportCaseRow caseRow) {
		List<CaseEventView> timeline = caseEventQueryService.getCaseTimeline(caseRow.id());
		if (timeline.isEmpty()) {
			return List.of(fallbackView(caseRow));
		}
		return timeline;
	}

	private CaseEventView fallbackView(ReportCaseRow caseRow) {
		return new CaseEventView(
				null,
				caseRow.id(),
				CaseActivityEventType.STATUS_CHANGED.name(),
				"Đổi trạng thái",
				"Trạng thái hồ sơ: " + caseRow.status(),
				"Hệ thống",
				"Hệ thống",
				caseRow.reportedAt(),
				"status-change",
				"INFO",
				List.of(new CaseEventView.DetailItem("Sang", caseRow.status())),
				null,
				caseRow.status());
	}

	private PublicTimelineEntry toPublicEntry(CaseEvent event) {
		InternalCaseStatus internalStatus = resolveInternalStatus(event);
		if (internalStatus == null) {
			return null;
		}
		return toPublicEntry(internalStatus, event.createdAt());
	}

	private static InternalCaseStatus resolveInternalStatus(CaseEvent event) {
		Map<String, Object> payload = CaseActivityPayloadMapper.parsePayload(event.payloadJson());
		if (event.eventType() == CaseActivityEventType.CASE_SUBMITTED) {
			return InternalCaseStatus.NEW;
		}
		Object toStatus = payload.get("toStatus");
		if (toStatus instanceof String statusName) {
			return InternalCaseStatus.valueOf(statusName);
		}
		return null;
	}

	private static PublicTimelineEntry toPublicEntry(InternalCaseStatus internalStatus, Instant changedAt) {
		PublicCaseStatus publicStatus = PublicStatusMapper.toPublic(internalStatus);
		return new PublicTimelineEntry(publicStatus, PublicStatusMapper.publicMessage(publicStatus), changedAt);
	}
}
