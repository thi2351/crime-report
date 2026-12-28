package com.crime_report.modules.evidence.service;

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

	static String storageObjectName(UUID evidenceId, String fileName) {
		if (fileName == null || fileName.isBlank()) {
			throw new IllegalArgumentException("fileName must not be blank");
		}
		String safeName = fileName.replace('\\', '_').replace('/', '_');
		return evidenceId + "_" + safeName;
	}

	default String buildStorageKey(UUID caseId, UUID evidenceId, String fileName) {
		return "cases/" + caseId + "/" + storageObjectName(evidenceId, fileName);
	}

	/**
	 * URL the browser PUTs the file to: presigned in S3 mode, otherwise {@code localUploadPath} on this
	 * backend.
	 */
	String createPresignedPutUrl(String storageKey, String localUploadPath, int expirySeconds);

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
