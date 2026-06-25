package com.crime_report.modules.reportCase.webModels;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InternalReportCaseDetailResponse(
		UUID id,
		String caseCode,
		String status,
		String categoryCode,
		String categoryName,
		String description,
		Instant occurredAt,
		Instant reportedAt,
		boolean hasWeapon,
		boolean isHappeningNow,
		boolean hasInjuredPeople,
		Integer urgencyScore,
		String urgencyLevel,
		String urgencyStatus,
		NormalizedLocationResponse location,
		UUID assignedUnitId,
		UUID assignedOfficerId,
		String assignedOfficerUsername,
		String assignedUnitName,
		int version,
		EvidenceSummaryResponse evidenceSummary,
		List<InternalStatusHistoryEntry> statusHistory,
		List<EvidenceItem> evidence) {

	public record EvidenceItem(
			UUID id,
			String fileName,
			String mimeType,
			String uploadStatus,
			long fileSize,
			Instant uploadExpiresAt,
			boolean visibleToCitizen,
			String uploaderType) {
	}
}
