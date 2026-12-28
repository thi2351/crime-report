package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.reportCase.activity.CaseEventView;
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
		UUID handlingUnitId,
		UUID primaryOfficerId,
		UUID receivingUnitId,
		String primaryOfficerUsername,
		String handlingUnitName,
		String receivingUnitName,
		int version,
		EvidenceSummaryResponse evidenceSummary,
		List<CaseEventView> activityLog,
		List<EvidenceItem> evidence,
		List<CaseStaffMemberResponse> caseStaff) {

	public record EvidenceItem(
			UUID id,
			String friendlyEvidenceId,
			String fileName,
			String mimeType,
			String uploadStatus,
			long fileSize,
			Instant uploadExpiresAt,
			boolean visibleToCitizen,
			String uploaderType) {
	}
}
