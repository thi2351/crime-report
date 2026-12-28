package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.reportCase.activity.PublicTimelineEntry;
import com.crime_report.modules.reportCase.closure.ClosureResultResponse;
import com.crime_report.modules.reportCase.lifecycle.PublicCaseStatus;
import java.time.Instant;
import java.util.List;

public record CitizenReportCaseDetailResponse(
		String caseCode,
		PublicCaseStatus publicStatus,
		String message,
		String description,
		String descriptionSummary,
		Instant occurredAt,
		Instant reportedAt,
		NormalizedLocationResponse location,
		List<PublicTimelineEntry> timeline,
		EvidenceSummaryResponse evidenceSummary,
		List<EvidenceItem> evidence,
		ClosureResultResponse closureResult) {

	public record EvidenceItem(
			String friendlyEvidenceId,
			String fileName,
			String mimeType,
			String uploadStatus,
			Instant uploadExpiresAt) {
	}
}
