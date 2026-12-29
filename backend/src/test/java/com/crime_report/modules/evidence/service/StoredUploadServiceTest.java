package com.crime_report.modules.evidence.service;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.evidence.docentities.EvidenceFileEntity;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoredUploadServiceTest {

	@Mock
	private EvidenceStorageService storageService;

	private StoredUploadService storedUploadService;

	@BeforeEach
	void setUp() {
		storedUploadService = new StoredUploadService(storageService, 24);
	}

	@Test
	void verify_passesWhenSizeAndMimeMatch() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(1024, "image/jpeg")));

		assertThatCode(() -> storedUploadService.verify("storage/key", evidence.getFileSize(), evidence.getMimeType()))
				.doesNotThrowAnyException();
	}

	@Test
	void verify_passesWhenStoredContentTypeHasCharsetSuffix() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(1024, "image/jpeg; charset=binary")));

		assertThatCode(() -> storedUploadService.verify("storage/key", evidence.getFileSize(), evidence.getMimeType()))
				.doesNotThrowAnyException();
	}

	@Test
	void verify_rejectsWhenStoredContentTypeMissing() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(1024, null)));

		assertThatThrownBy(() -> storedUploadService.verify("storage/key", evidence.getFileSize(), evidence.getMimeType()))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_MIME_MISMATCH));
	}

	@Test
	void verify_rejectsWhenObjectMissing() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> storedUploadService.verify("storage/key", evidence.getFileSize(), evidence.getMimeType()))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_OBJECT_NOT_FOUND));
	}

	@Test
	void verify_rejectsSizeMismatch() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(512, "image/jpeg")));

		assertThatThrownBy(() -> storedUploadService.verify("storage/key", evidence.getFileSize(), evidence.getMimeType()))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_SIZE_MISMATCH));
	}

	@Test
	void verify_rejectsMimeMismatch() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(1024, "application/pdf")));

		assertThatThrownBy(() -> storedUploadService.verify("storage/key", evidence.getFileSize(), evidence.getMimeType()))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_MIME_MISMATCH));
	}

	@Test
	void verify_skipsSizeCheckWhenDeclaredSizeZero() {
		var evidence = pendingEvidence(0, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(512, "image/jpeg")));

		assertThatCode(() -> storedUploadService.verify("storage/key", evidence.getFileSize(), evidence.getMimeType()))
				.doesNotThrowAnyException();
	}

	private static EvidenceFileEntity pendingEvidence(long fileSize, String mimeType) {
		Instant now = Instant.now();
		var entity = new EvidenceFileEntity();
		entity.setId(UUID.randomUUID());
		entity.setFriendlyEvidenceId("photo.jpg");
		entity.setCaseId(UUID.randomUUID());
		entity.setFileName("photo.jpg");
		entity.setMimeType(mimeType);
		entity.setFileSize(fileSize);
		entity.setStorageKey("storage/key");
		entity.setUploadStatus(EvidenceUploadStatus.PendingUpload);
		entity.setUploadedByUserId(UUID.randomUUID());
		entity.setUploaderType(EvidenceUploaderType.CITIZEN);
		entity.setCreatedAt(now);
		entity.setUpdatedAt(now);
		return entity;
	}
}
