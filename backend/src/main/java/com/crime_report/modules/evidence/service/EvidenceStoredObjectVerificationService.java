package com.crime_report.modules.evidence.service;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.evidence.docEntities.EvidenceFileEntity;
import com.crime_report.shared.exception.Errors;
import org.springframework.stereotype.Service;

@Service
public class EvidenceStoredObjectVerificationService {

	private final EvidenceStorageService storageService;

	public EvidenceStoredObjectVerificationService(EvidenceStorageService storageService) {
		this.storageService = storageService;
	}

	public void verifyForConfirm(EvidenceFileEntity evidence) {
		var metadata = storageService.getObjectMetadata(evidence.getStorageKey())
				.orElseThrow(() -> Errors.badRequest(EvidenceErrors.EVIDENCE_OBJECT_NOT_FOUND));

		if (evidence.getFileSize() > 0 && metadata.contentLength() != evidence.getFileSize()) {
			throw Errors.badRequest(EvidenceErrors.EVIDENCE_SIZE_MISMATCH);
		}

		if (hasText(metadata.contentType()) && hasText(evidence.getMimeType())
				&& !mimeTypesMatch(evidence.getMimeType(), metadata.contentType())) {
			throw Errors.badRequest(EvidenceErrors.EVIDENCE_MIME_MISMATCH);
		}
	}

	static boolean mimeTypesMatch(String declaredMimeType, String storedContentType) {
		return normalizeMimeType(declaredMimeType).equals(normalizeMimeType(storedContentType));
	}

	static String normalizeMimeType(String mimeType) {
		if (mimeType == null) {
			return "";
		}
		String trimmed = mimeType.trim();
		int semicolon = trimmed.indexOf(';');
		if (semicolon >= 0) {
			trimmed = trimmed.substring(0, semicolon);
		}
		return trimmed.trim().toLowerCase();
	}

	private static boolean hasText(String value) {
		return value != null && !value.isBlank();
	}
}
