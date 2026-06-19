package com.crime_report.modules.evidence.webModels;

import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record InitiateEvidenceUploadRequest(
		@NotEmpty @Valid List<EvidenceFileMetadataRequest> files) {

	public List<EvidenceUploadOrchestrator.EvidenceFileMetadata> toMetadata() {
		return files.stream()
				.map(EvidenceFileMetadataRequest::toMetadata)
				.toList();
	}
}
