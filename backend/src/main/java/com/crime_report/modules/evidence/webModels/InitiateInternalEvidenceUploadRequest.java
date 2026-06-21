package com.crime_report.modules.evidence.webModels;

import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.Arrays;
import java.util.List;

public record InitiateInternalEvidenceUploadRequest(
		boolean visibleToCitizen,
		@NotEmpty @Valid EvidenceFileMetadataRequest[] files) {

	public List<EvidenceUploadOrchestrator.EvidenceFileMetadata> toMetadata() {
		return Arrays.stream(files)
				.map(EvidenceFileMetadataRequest::toMetadata)
				.toList();
	}
}
