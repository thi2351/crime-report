package com.crime_report.modules.evidence.webModels;

import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;

import java.util.List;

public record InitiateEvidenceUploadResponse(List<EvidenceUploadUrlItem> uploadUrls) {

	public static InitiateEvidenceUploadResponse from(List<EvidenceUploadOrchestrator.EvidenceUploadUrl> urls) {
		return new InitiateEvidenceUploadResponse(urls.stream()
				.map(u -> new EvidenceUploadUrlItem(u.friendlyEvidenceId(), u.uploadUrl()))
				.toList());
	}

	public record EvidenceUploadUrlItem(String friendlyEvidenceId, String uploadUrl) {
	}
}
