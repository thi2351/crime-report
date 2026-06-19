package com.crime_report.modules.evidence.webModels;

import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record InitiateInternalEvidenceUploadRequest(
		@NotNull Boolean visibleToCitizen,
		@NotEmpty @Valid List<EvidenceFileMetadataRequest> files) {

	public InitiateInternalEvidenceUploadRequest {
		if (visibleToCitizen == null) {
			visibleToCitizen = false;
		}
	}

	public List<EvidenceUploadOrchestrator.EvidenceFileMetadata> toMetadata() {
		return files.stream()
				.map(EvidenceFileMetadataRequest::toMetadata)
				.toList();
	}
}
