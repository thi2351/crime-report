package com.crime_report.modules.evidence.service;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.evidence.config.EvidenceUploadLimitsProperties;
import com.crime_report.shared.exception.Errors;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
			throw Errors.badRequest(EvidenceErrors.EVIDENCE_TOO_MANY_FILES);
		}
		Set<String> fileNames = new HashSet<>();
		for (EvidenceUploadOrchestrator.EvidenceFileMetadata file : files) {
			if (!fileNames.add(file.fileName())) {
				throw Errors.badRequest(EvidenceErrors.EVIDENCE_DUPLICATE_FILE_NAME);
			}
			if (file.fileSize() > limits.getMaxFileSizeBytes()) {
				throw Errors.badRequest(EvidenceErrors.EVIDENCE_FILE_TOO_LARGE);
			}
			if (!isAllowedMimeType(file.mimeType())) {
				throw Errors.badRequest(EvidenceErrors.EVIDENCE_MIME_NOT_ALLOWED);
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
