package com.crime_report.modules.evidence.webModels;

import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record EvidenceFileMetadataRequest(
		@NotBlank String fileName,
		@NotBlank String mimeType,
		@Positive long fileSize) {

	public EvidenceUploadOrchestrator.EvidenceFileMetadata toMetadata() {
		return new EvidenceUploadOrchestrator.EvidenceFileMetadata(fileName, mimeType, fileSize);
	}
}
