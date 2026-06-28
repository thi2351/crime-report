package com.crime_report.modules.evidence.business.command;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.docEntities.EvidenceFileEntity;
import com.crime_report.modules.evidence.docEntities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Answers;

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
class CancelPendingUploadsHandlerTest {

	@Mock(answer = Answers.CALLS_REAL_METHODS)
	private EvidenceFileJpaRepository evidenceRepository;

	@Mock
	private CurrentUserService currentUserService;

	@Mock
	private CaseAccessPolicy caseAccessPolicy;

	@Mock
	private ReportCaseJdbcRepository reportCaseRepository;

	@Mock
	private EvidenceStorageService storageService;

	private CancelPendingUploadsHandler handler;

	private UUID userId;
	private UUID caseId;
	private CurrentUser user;

	@BeforeEach
	void setUp() {
		handler = new CancelPendingUploadsHandler(
				evidenceRepository,
				currentUserService,
				caseAccessPolicy,
				reportCaseRepository,
				storageService);
		userId = UUID.randomUUID();
		caseId = UUID.randomUUID();
		user = new CurrentUser(userId, "citizen", AccountType.CITIZEN, List.of(RoleCode.CITIZEN), List.of());
		when(currentUserService.requireCurrentUser()).thenReturn(user);
	}

	@Test
	void batchCancel_cancelsAllOwnCitizenPendingRows() {
		var first = pendingEvidence(userId, "key/1");
		var second = pendingEvidence(userId, "key/2");
		when(evidenceRepository.findByCaseIdAndUploadStatus(caseId, EvidenceUploadStatus.PendingUpload))
				.thenReturn(List.of(first, second));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, caseId);
		when(storageService.objectExists(any())).thenReturn(false);

		int count = handler.handle(new CancelPendingUploadsCommand(caseId, null));

		assertThat(count).isEqualTo(2);
		assertThat(first.getUploadStatus()).isEqualTo(EvidenceUploadStatus.Expired);
		assertThat(second.getUploadStatus()).isEqualTo(EvidenceUploadStatus.Expired);
		verify(evidenceRepository).save(first);
		verify(evidenceRepository).save(second);
	}

	@Test
	void batchCancel_partialCancelOnlyMatchingIds() {
		var first = pendingEvidence(userId, "key/1");
		var second = pendingEvidence(userId, "key/2");
		var third = pendingEvidence(userId, "key/3");
		when(evidenceRepository.findByCaseIdAndUploadStatus(caseId, EvidenceUploadStatus.PendingUpload))
				.thenReturn(List.of(first, second, third));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, caseId);
		when(storageService.objectExists(any())).thenReturn(false);

		int count = handler.handle(new CancelPendingUploadsCommand(caseId, List.of(first.getFriendlyEvidenceId(), second.getFriendlyEvidenceId())));

		assertThat(count).isEqualTo(2);
		assertThat(first.getUploadStatus()).isEqualTo(EvidenceUploadStatus.Expired);
		assertThat(second.getUploadStatus()).isEqualTo(EvidenceUploadStatus.Expired);
		assertThat(third.getUploadStatus()).isEqualTo(EvidenceUploadStatus.PendingUpload);
		verify(evidenceRepository, never()).save(third);
	}

	@Test
	void batchCancel_skipsIneligibleIdsWithoutError() {
		var pending = pendingEvidence(userId, "key/1");
		when(evidenceRepository.findByCaseIdAndUploadStatus(caseId, EvidenceUploadStatus.PendingUpload))
				.thenReturn(List.of(pending));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, caseId);
		when(storageService.objectExists(any())).thenReturn(false);

		int count = handler.handle(new CancelPendingUploadsCommand(
				caseId, List.of(pending.getFriendlyEvidenceId(), "EVD-MISSING-1", "EVD-MISSING-2")));

		assertThat(count).isEqualTo(1);
	}

	@Test
	void batchCancel_skipsInternalUploaderType() {
		var citizen = pendingEvidence(userId, "key/1");
		var internal = pendingEvidence(userId, "key/2");
		internal.setUploaderType(EvidenceUploaderType.INTERNAL);
		when(evidenceRepository.findByCaseIdAndUploadStatus(caseId, EvidenceUploadStatus.PendingUpload))
				.thenReturn(List.of(citizen, internal));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, caseId);
		when(storageService.objectExists(any())).thenReturn(false);

		int count = handler.handle(new CancelPendingUploadsCommand(caseId, null));

		assertThat(count).isEqualTo(1);
		assertThat(citizen.getUploadStatus()).isEqualTo(EvidenceUploadStatus.Expired);
		assertThat(internal.getUploadStatus()).isEqualTo(EvidenceUploadStatus.PendingUpload);
	}

	@Test
	void batchCancel_skipsNonInitiatorRows() {
		var own = pendingEvidence(userId, "key/1");
		var other = pendingEvidence(UUID.randomUUID(), "key/2");
		when(evidenceRepository.findByCaseIdAndUploadStatus(caseId, EvidenceUploadStatus.PendingUpload))
				.thenReturn(List.of(own, other));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, caseId);
		when(storageService.objectExists(any())).thenReturn(false);

		int count = handler.handle(new CancelPendingUploadsCommand(caseId, null));

		assertThat(count).isEqualTo(1);
		assertThat(other.getUploadStatus()).isEqualTo(EvidenceUploadStatus.PendingUpload);
	}

	@Test
	void batchCancel_deletesStorageWhenObjectExists() {
		var evidence = pendingEvidence(userId, "key/1");
		when(evidenceRepository.findByCaseIdAndUploadStatus(caseId, EvidenceUploadStatus.PendingUpload))
				.thenReturn(List.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, caseId);
		when(storageService.objectExists("key/1")).thenReturn(true);

		handler.handle(new CancelPendingUploadsCommand(caseId, null));

		verify(storageService).deleteObject("key/1");
	}

	@Test
	void batchCancel_stillMarksExpiredWhenDeleteFails() {
		var evidence = pendingEvidence(userId, "key/1");
		when(evidenceRepository.findByCaseIdAndUploadStatus(caseId, EvidenceUploadStatus.PendingUpload))
				.thenReturn(List.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, caseId);
		when(storageService.objectExists("key/1")).thenReturn(true);
		doThrow(new IllegalStateException("delete failed")).when(storageService).deleteObject("key/1");

		int count = handler.handle(new CancelPendingUploadsCommand(caseId, null));

		assertThat(count).isEqualTo(1);
		assertThat(evidence.getUploadStatus()).isEqualTo(EvidenceUploadStatus.Expired);
	}

	@Test
	void singleCancel_marksExpiredAndDeletesStorage() {
		var evidence = pendingEvidence(userId, "key/1");
		String friendlyEvidenceId = evidence.getFriendlyEvidenceId();
		when(evidenceRepository.findByFriendlyEvidenceId(friendlyEvidenceId)).thenReturn(Optional.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, caseId);
		when(storageService.objectExists("key/1")).thenReturn(true);

		var result = handler.cancelSingle(friendlyEvidenceId);

		verify(storageService).deleteObject("key/1");
		assertThat(result.friendlyEvidenceId()).isEqualTo(friendlyEvidenceId);
		assertThat(result.uploadStatus()).isEqualTo(EvidenceUploadStatus.Expired);
	}

	@Test
	void singleCancel_rejectsUploadedStatus() {
		var evidence = pendingEvidence(userId, "key/1");
		evidence.setUploadStatus(EvidenceUploadStatus.Uploaded);
		String friendlyEvidenceId = evidence.getFriendlyEvidenceId();
		when(evidenceRepository.findByFriendlyEvidenceId(friendlyEvidenceId)).thenReturn(Optional.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, caseId);

		assertThatThrownBy(() -> handler.cancelSingle(friendlyEvidenceId))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value()).isEqualTo(403));

		verify(storageService, never()).deleteObject(any());
	}

	@Test
	void singleCancel_rejectsInitiatorMismatch() {
		var evidence = pendingEvidence(UUID.randomUUID(), "key/1");
		String friendlyEvidenceId = evidence.getFriendlyEvidenceId();
		when(evidenceRepository.findByFriendlyEvidenceId(friendlyEvidenceId)).thenReturn(Optional.of(evidence));
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, caseId);

		assertThatThrownBy(() -> handler.cancelSingle(friendlyEvidenceId))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_UPLOAD_USER_MISMATCH));
	}

	@Test
	void singleCancel_rejectsInternalUploaderType() {
		var evidence = pendingEvidence(userId, "key/1");
		evidence.setUploaderType(EvidenceUploaderType.INTERNAL);
		String friendlyEvidenceId = evidence.getFriendlyEvidenceId();
		when(evidenceRepository.findByFriendlyEvidenceId(friendlyEvidenceId)).thenReturn(Optional.of(evidence));

		assertThatThrownBy(() -> handler.cancelSingle(friendlyEvidenceId))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_UPLOAD_NOT_ALLOWED));

		verify(caseAccessPolicy, never()).requireCaseOwner(any(), any());
	}

	private EvidenceFileEntity pendingEvidence(UUID uploadedByUserId, String storageKey) {
		String fileName = "photo-" + storageKey.replace('/', '-') + ".jpg";
		Instant now = Instant.now();
		var entity = new EvidenceFileEntity();
		entity.setId(UUID.randomUUID());
		entity.setFriendlyEvidenceId(fileName);
		entity.setCaseId(caseId);
		entity.setFileName(fileName);
		entity.setMimeType("image/jpeg");
		entity.setFileSize(1024);
		entity.setStorageKey(storageKey);
		entity.setUploadStatus(EvidenceUploadStatus.PendingUpload);
		entity.setUploadedByUserId(uploadedByUserId);
		entity.setUploaderType(EvidenceUploaderType.CITIZEN);
		entity.setCreatedAt(now);
		entity.setUpdatedAt(now);
		return entity;
	}
}
