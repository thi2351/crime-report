package com.crime_report.modules.reportCase.business.command;

import java.time.Instant;
import java.util.List;

public record SubmitReportCaseCommand(
		String categoryCode,
		String description,
		Instant occurredAt,
		Double latitude,
		Double longitude,
		String provinceCode,
		String wardCode,
		String addressText,
		UrgencyAnswers urgencyAnswers,
		List<EvidenceFileMetadata> evidenceFiles,
		boolean anonymityAcknowledged,
		String subjectLookupKey) {

	public record UrgencyAnswers(boolean hasWeapon, boolean isHappeningNow, boolean hasInjuredPeople) {
	}

	public record EvidenceFileMetadata(String fileName, String mimeType, long fileSize) {
	}
}
