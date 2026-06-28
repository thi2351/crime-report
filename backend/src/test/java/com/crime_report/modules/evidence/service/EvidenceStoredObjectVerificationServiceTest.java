package com.crime_report.modules.evidence.service;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.evidence.docEntities.EvidenceFileEntity;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.shared.exception.Errors;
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
class EvidenceStoredObjectVerificationServiceTest {

	@Mock
	private EvidenceStorageService storageService;

	private EvidenceStoredObjectVerificationService verificationService;

	@BeforeEach
	void setUp() {
		verificationService = new EvidenceStoredObjectVerificationService(storageService);
	}

	@Test
	void verifyForConfirm_passesWhenSizeAndMimeMatch() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(1024, "image/jpeg")));

		assertThatCode(() -> verificationService.verifyForConfirm(evidence))
				.doesNotThrowAnyException();
	}

	@Test
	void verifyForConfirm_passesWhenStoredContentTypeHasCharsetSuffix() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(1024, "image/jpeg; charset=binary")));

		assertThatCode(() -> verificationService.verifyForConfirm(evidence))
				.doesNotThrowAnyException();
	}

	@Test
	void verifyForConfirm_skipsMimeCheckWhenStoredContentTypeMissing() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(1024, null)));

		assertThatCode(() -> verificationService.verifyForConfirm(evidence))
				.doesNotThrowAnyException();
	}

	@Test
	void verifyForConfirm_rejectsWhenObjectMissing() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> verificationService.verifyForConfirm(evidence))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_OBJECT_NOT_FOUND));
	}

	@Test
	void verifyForConfirm_rejectsSizeMismatch() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(512, "image/jpeg")));

		assertThatThrownBy(() -> verificationService.verifyForConfirm(evidence))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_SIZE_MISMATCH));
	}

	@Test
	void verifyForConfirm_rejectsMimeMismatch() {
		var evidence = pendingEvidence(1024, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(1024, "application/pdf")));

		assertThatThrownBy(() -> verificationService.verifyForConfirm(evidence))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_MIME_MISMATCH));
	}

	@Test
	void verifyForConfirm_skipsSizeCheckWhenDeclaredSizeZero() {
		var evidence = pendingEvidence(0, "image/jpeg");
		when(storageService.getObjectMetadata("storage/key"))
				.thenReturn(Optional.of(new StoredObjectMetadata(512, "image/jpeg")));

		assertThatCode(() -> verificationService.verifyForConfirm(evidence))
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
