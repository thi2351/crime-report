package com.crime_report.modules.evidence.service;

import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.EvidenceErrors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;

/**
 * Upload steps shared by case evidence and closure attachments. Callers keep their own tables,
 * access rules and status checks.
 */
@Service
public class StoredUploadService {

	public record PreparedUpload(String storageBucket, String storageKey, String uploadUrl, Instant expiresAt) {
	}

	private final EvidenceStorageService storageService;
	private final int uploadTtlSeconds;

	public StoredUploadService(
			EvidenceStorageService storageService,
			@Value("${app.evidence.upload-ttl-hours:24}") int uploadTtlHours) {
		this.storageService = storageService;
		this.uploadTtlSeconds = uploadTtlHours * 3600;
	}

	/** @param localUploadPath endpoint that receives the content when files are stored on local disk */
	public PreparedUpload prepare(String storageKey, String localUploadPath, Instant now) {
		return new PreparedUpload(
				storageService.bucket(),
				storageKey,
				storageService.createPresignedPutUrl(storageKey, localUploadPath, uploadTtlSeconds),
				now.plusSeconds(uploadTtlSeconds));
	}

	/** Local storage only: in S3 mode the browser uploads straight to the presigned URL. */
	public void writeContent(
			String storageKey, Instant expiresAt, long declaredSize, InputStream body, long contentLength) {
		if (expiresAt != null && expiresAt.isBefore(Instant.now())) {
			throw Errors.forbidden(new ErrorItem("upload", "expired", "Upload URL has expired"));
		}
		if (contentLength > 0 && declaredSize > 0 && contentLength != declaredSize) {
			throw Errors.badRequest(
					new ErrorItem("upload", "size_mismatch", "Content-Length does not match declared file size"));
		}
		storageService.writeObject(storageKey, body, contentLength);
	}

	/** Checks that the stored file exists and matches what the client declared. */
	public void verify(String storageKey, long declaredSize, String declaredMimeType) {
		var metadata = storageService.getObjectMetadata(storageKey)
				.orElseThrow(() -> Errors.badRequest(EvidenceErrors.EVIDENCE_OBJECT_NOT_FOUND));

		if (declaredSize > 0 && metadata.contentLength() != declaredSize) {
			throw Errors.badRequest(EvidenceErrors.EVIDENCE_SIZE_MISMATCH);
		}

		if (hasText(declaredMimeType)) {
			if (!hasText(metadata.contentType())
					|| !normalizeMimeType(declaredMimeType).equals(normalizeMimeType(metadata.contentType()))) {
				throw Errors.badRequest(EvidenceErrors.EVIDENCE_MIME_MISMATCH);
			}
		}
	}

	private static String normalizeMimeType(String mimeType) {
		int semicolon = mimeType.indexOf(';');
		String type = semicolon >= 0 ? mimeType.substring(0, semicolon) : mimeType;
		return type.trim().toLowerCase();
	}

	private static boolean hasText(String value) {
		return value != null && !value.isBlank();
	}
}
