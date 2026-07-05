package com.crime_report.modules.evidence.service;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;

import java.util.List;
import java.util.UUID;

public record InitiateEvidenceAppendCommand(
		CurrentUser user,
		String caseCode,
		UUID caseId,
		EvidenceUploaderType uploaderType,
		boolean visibleToCitizen,
		List<EvidenceUploadOrchestrator.EvidenceFileMetadata> files) {
}
