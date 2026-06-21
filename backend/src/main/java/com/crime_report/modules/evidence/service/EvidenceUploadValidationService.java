package com.crime_report.modules.evidence.service;

import com.crime_report.modules.evidence.config.EvidenceUploadLimitsProperties;
import com.crime_report.shared.exception.Errors;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EvidenceUploadValidationService {

	private final EvidenceUploadLimitsProperties limits;

	public EvidenceUploadValidationService(EvidenceUploadLimitsProperties limits) {
		this.limits = limits;
	}

	public void validateFiles(List<EvidenceUploadOrchestrator.EvidenceFileMetadata> files) {
		if (files == null || files.isEmpty()) {
			return;
		}
		if (files.size() > limits.getMaxFilesPerRequest()) {
			throw Errors.badRequest(Errors.EVIDENCE_TOO_MANY_FILES);
		}
		for (EvidenceUploadOrchestrator.EvidenceFileMetadata file : files) {
			if (file.fileSize() > limits.getMaxFileSizeBytes()) {
				throw Errors.badRequest(Errors.EVIDENCE_FILE_TOO_LARGE);
			}
			if (!isAllowedMimeType(file.mimeType())) {
				throw Errors.badRequest(Errors.EVIDENCE_MIME_NOT_ALLOWED);
			}
		}
	}

	private boolean isAllowedMimeType(String mimeType) {
		if (mimeType == null || mimeType.isBlank()) {
			return false;
		}
		String normalized = mimeType.trim().toLowerCase();
		return limits.getAllowedMimePrefixes().stream()
				.anyMatch(prefix -> normalized.startsWith(prefix.toLowerCase()));
	}
}
