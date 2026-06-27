package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.docEntities.EvidenceFileEntity;
import com.crime_report.modules.evidence.docEntities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.evidence.service.CaseEvidenceUploadPolicy;
import com.crime_report.modules.evidence.service.EvidenceStoredObjectVerificationService;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConfirmEvidenceUploadHandlerTest {

	@Mock
	private EvidenceFileJpaRepository evidenceRepository;

	@Mock
	private CurrentUserService currentUserService;

	@Mock
	private CaseAccessPolicy caseAccessPolicy;

	@Mock
	private CaseEvidenceUploadPolicy uploadPolicy;

	@Mock
	private EvidenceStoredObjectVerificationService storedObjectVerificationService;

	@Mock
	private CaseActivityRecorder activityRecorder;

	private ConfirmEvidenceUploadHandler handler;

	private UUID userId;
	private CurrentUser user;

	@BeforeEach
	void setUp() {
		handler = new ConfirmEvidenceUploadHandler(
				evidenceRepository,
				currentUserService,
				caseAccessPolicy,
				uploadPolicy,
				storedObjectVerificationService,
				activityRecorder);
		userId = UUID.randomUUID();
		user = new CurrentUser(userId, "citizen", AccountType.CITIZEN, List.of(RoleCode.CITIZEN), List.of());
		when(currentUserService.requireCurrentUser()).thenReturn(user);
	}

	@Test
	void confirm_marksUploadedWhenVerificationPasses() {
		UUID evidenceId = UUID.randomUUID();
		EvidenceFileEntity evidence = pendingEvidence(evidenceId, userId);
		when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, evidence.getCaseId());
		doNothing().when(uploadPolicy).requireInitiator(user, userId);
		doNothing().when(storedObjectVerificationService).verifyForConfirm(evidence);

		var result = handler.handle(new ConfirmEvidenceUploadCommand(evidenceId));

		ArgumentCaptor<EvidenceFileEntity> saved = ArgumentCaptor.forClass(EvidenceFileEntity.class);
		verify(evidenceRepository).save(saved.capture());
		assertThat(saved.getValue().getUploadStatus()).isEqualTo(EvidenceUploadStatus.Uploaded);
		assertThat(saved.getValue().getConfirmedAt()).isNotNull();
		assertThat(saved.getValue().getUploadedAt()).isNotNull();
		assertThat(saved.getValue().getUpdatedAt()).isNotNull();
		assertThat(result.evidenceId()).isEqualTo(evidenceId);
		assertThat(result.uploadStatus()).isEqualTo(EvidenceUploadStatus.Uploaded);
		assertThat(result.uploadedAt()).isNotNull();
	}

	@Test
	void confirm_rejectsWhenObjectMissing() {
		UUID evidenceId = UUID.randomUUID();
		EvidenceFileEntity evidence = pendingEvidence(evidenceId, userId);
		when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, evidence.getCaseId());
		doNothing().when(uploadPolicy).requireInitiator(user, userId);
		doThrow(Errors.badRequest(Errors.EVIDENCE_OBJECT_NOT_FOUND))
				.when(storedObjectVerificationService).verifyForConfirm(evidence);

		assertThatThrownBy(() -> handler.handle(new ConfirmEvidenceUploadCommand(evidenceId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(Errors.EVIDENCE_OBJECT_NOT_FOUND));

		verify(evidenceRepository, never()).save(any());
	}

	@Test
	void confirm_rejectsWhenSizeMismatch() {
		UUID evidenceId = UUID.randomUUID();
		EvidenceFileEntity evidence = pendingEvidence(evidenceId, userId);
		when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, evidence.getCaseId());
		doNothing().when(uploadPolicy).requireInitiator(user, userId);
		doThrow(Errors.badRequest(Errors.EVIDENCE_SIZE_MISMATCH))
				.when(storedObjectVerificationService).verifyForConfirm(evidence);

		assertThatThrownBy(() -> handler.handle(new ConfirmEvidenceUploadCommand(evidenceId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(Errors.EVIDENCE_SIZE_MISMATCH));

		verify(evidenceRepository, never()).save(any());
	}

	@Test
	void confirm_rejectsWhenMimeMismatch() {
		UUID evidenceId = UUID.randomUUID();
		EvidenceFileEntity evidence = pendingEvidence(evidenceId, userId);
		when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, evidence.getCaseId());
		doNothing().when(uploadPolicy).requireInitiator(user, userId);
		doThrow(Errors.badRequest(Errors.EVIDENCE_MIME_MISMATCH))
				.when(storedObjectVerificationService).verifyForConfirm(evidence);

		assertThatThrownBy(() -> handler.handle(new ConfirmEvidenceUploadCommand(evidenceId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(Errors.EVIDENCE_MIME_MISMATCH));

		verify(evidenceRepository, never()).save(any());
	}

	@Test
	void confirm_idempotentWhenAlreadyUploaded() {
		UUID evidenceId = UUID.randomUUID();
		Instant uploadedAt = Instant.parse("2026-06-22T10:05:00Z");
		EvidenceFileEntity evidence = pendingEvidence(evidenceId, userId);
		evidence.setUploadStatus(EvidenceUploadStatus.Uploaded);
		evidence.setUploadedAt(uploadedAt);
		when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, evidence.getCaseId());
		doNothing().when(uploadPolicy).requireInitiator(user, userId);

		var result = handler.handle(new ConfirmEvidenceUploadCommand(evidenceId));

		verify(storedObjectVerificationService, never()).verifyForConfirm(any());
		verify(evidenceRepository, never()).save(any());
		assertThat(result.evidenceId()).isEqualTo(evidenceId);
		assertThat(result.uploadStatus()).isEqualTo(EvidenceUploadStatus.Uploaded);
		assertThat(result.uploadedAt()).isEqualTo(uploadedAt);
	}

	@Test
	void confirm_rejectsExpiredStatus() {
		UUID evidenceId = UUID.randomUUID();
		EvidenceFileEntity evidence = pendingEvidence(evidenceId, userId);
		evidence.setUploadStatus(EvidenceUploadStatus.Expired);
		when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, evidence.getCaseId());
		doNothing().when(uploadPolicy).requireInitiator(user, userId);

		assertThatThrownBy(() -> handler.handle(new ConfirmEvidenceUploadCommand(evidenceId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value()).isEqualTo(403));
	}

	@Test
	void confirm_rejectsDeletedStatus() {
		UUID evidenceId = UUID.randomUUID();
		EvidenceFileEntity evidence = pendingEvidence(evidenceId, userId);
		evidence.setUploadStatus(EvidenceUploadStatus.Deleted);
		when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, evidence.getCaseId());
		doNothing().when(uploadPolicy).requireInitiator(user, userId);

		assertThatThrownBy(() -> handler.handle(new ConfirmEvidenceUploadCommand(evidenceId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value()).isEqualTo(403));
	}

	@Test
	void confirm_rejectsInternalUploaderType() {
		UUID evidenceId = UUID.randomUUID();
		EvidenceFileEntity evidence = pendingEvidence(evidenceId, userId);
		evidence.setUploaderType(EvidenceUploaderType.INTERNAL);
		when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.of(evidence));

		assertThatThrownBy(() -> handler.handle(new ConfirmEvidenceUploadCommand(evidenceId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(Errors.EVIDENCE_UPLOAD_NOT_ALLOWED));

		verify(caseAccessPolicy, never()).requireCaseOwner(any(), any());
	}

	@Test
	void confirm_rejectsInitiatorMismatch() {
		UUID evidenceId = UUID.randomUUID();
		EvidenceFileEntity evidence = pendingEvidence(evidenceId, UUID.randomUUID());
		when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, evidence.getCaseId());
		doThrow(Errors.forbidden(Errors.EVIDENCE_UPLOAD_USER_MISMATCH))
				.when(uploadPolicy).requireInitiator(user, evidence.getUploadedByUserId());

		assertThatThrownBy(() -> handler.handle(new ConfirmEvidenceUploadCommand(evidenceId)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(Errors.EVIDENCE_UPLOAD_USER_MISMATCH));
	}

	private static EvidenceFileEntity pendingEvidence(UUID evidenceId, UUID uploadedByUserId) {
		Instant now = Instant.now();
		var entity = new EvidenceFileEntity();
		entity.setId(evidenceId);
		entity.setCaseId(UUID.randomUUID());
		entity.setFileName("photo.jpg");
		entity.setFileType("Image");
		entity.setMimeType("image/jpeg");
		entity.setFileSize(1024);
		entity.setStorageBucket("local");
		entity.setStorageKey("storage/key");
		entity.setUploadStatus(EvidenceUploadStatus.PendingUpload);
		entity.setUploadExpiresAt(now.plusSeconds(3600));
		entity.setUploadedByUserId(uploadedByUserId);
		entity.setUploaderType(EvidenceUploaderType.CITIZEN);
		entity.setCreatedAt(now);
		entity.setUpdatedAt(now);
		return entity;
	}
}
