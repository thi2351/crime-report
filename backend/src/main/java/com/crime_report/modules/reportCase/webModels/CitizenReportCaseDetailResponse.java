package com.crime_report.modules.reportCase.webModels;

import com.crime_report.modules.reportCase.domain.PublicCaseStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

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
		List<EvidenceItem> evidence) {

	public record EvidenceItem(
			UUID evidenceId,
			String fileName,
			String mimeType,
			String uploadStatus,
			Instant uploadExpiresAt) {
	}
}
