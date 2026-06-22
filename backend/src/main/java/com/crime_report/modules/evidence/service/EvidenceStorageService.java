package com.crime_report.modules.evidence.service;

import com.crime_report.modules.evidence.domain.EvidenceUploaderType;

import java.io.InputStream;
import java.util.Optional;
import java.util.UUID;

/**
 * Evidence file storage — one active implementation per {@code app.evidence.storage.mode}.
 */
public interface EvidenceStorageService {

	String locationLabel();

	default String bucket() {
		return locationLabel();
	}

	String buildStorageKey(UUID caseId, UUID evidenceId, String fileName);

	default String createPresignedPutUrl(String storageKey, int expirySeconds) {
		return createPresignedPutUrl(storageKey, expirySeconds, EvidenceUploaderType.CITIZEN);
	}

	String createPresignedPutUrl(String storageKey, int expirySeconds, EvidenceUploaderType uploaderType);

	Optional<StoredObjectMetadata> getObjectMetadata(String storageKey);

	Optional<StoredObjectContent> openObject(String storageKey);

	default boolean objectExists(String storageKey) {
		return getObjectMetadata(storageKey).isPresent();
	}

	void writeObject(String storageKey, InputStream inputStream, long contentLength);

	void deleteObject(String storageKey);

	static String resolveFileType(String mimeType) {
		if (mimeType == null) {
			return "File";
		}
		if (mimeType.startsWith("image/")) {
			return "Image";
		}
		if (mimeType.startsWith("video/")) {
			return "Video";
		}
		if (mimeType.startsWith("audio/")) {
			return "Audio";
		}
		return "File";
	}
}
