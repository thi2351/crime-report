package com.crime_report.modules.reportCase.business.command;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record SubmitReportCaseCommand(
		String categoryCode,
		String description,
		Instant occurredAt,
		Double latitude,
		Double longitude,
		String provinceCode,
		String wardCode,
		String addressText,
		Map<String, Boolean> urgencyAnswers,
		List<EvidenceFileMetadata> evidenceFiles,
		boolean anonymityAcknowledged,
		String subjectLookupKey) {

	public static Map<String, Boolean> normalizeUrgencyAnswers(Map<String, Boolean> raw) {
		if (raw == null || raw.isEmpty()) {
			return Map.of();
		}
		Map<String, Boolean> normalized = new LinkedHashMap<>();
		for (var entry : raw.entrySet()) {
			if (entry.getKey() == null || entry.getKey().isBlank()) {
				continue;
			}
			normalized.put(entry.getKey().trim().toUpperCase(), Boolean.TRUE.equals(entry.getValue()));
		}
		return normalized;
	}

	public record EvidenceFileMetadata(String fileName, String mimeType, long fileSize) {
	}
}
