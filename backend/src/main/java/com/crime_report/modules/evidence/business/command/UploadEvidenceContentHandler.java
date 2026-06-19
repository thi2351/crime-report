package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.docEntities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.service.CaseEvidenceUploadPolicy;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Instant;
import java.util.UUID;

@Service
public class UploadEvidenceContentHandler {

	private final EvidenceFileJpaRepository evidenceRepository;
	private final CurrentUserService currentUserService;
	private final CaseEvidenceUploadPolicy uploadPolicy;
	private final EvidenceStorageService storageService;

	public UploadEvidenceContentHandler(
			EvidenceFileJpaRepository evidenceRepository,
			CurrentUserService currentUserService,
			CaseEvidenceUploadPolicy uploadPolicy,
			EvidenceStorageService storageService) {
		this.evidenceRepository = evidenceRepository;
		this.currentUserService = currentUserService;
		this.uploadPolicy = uploadPolicy;
		this.storageService = storageService;
	}

	@Transactional
	public void handleCitizen(UUID evidenceId, InputStream body, long contentLength) {
		handle(evidenceId, EvidenceUploaderType.CITIZEN, body, contentLength);
	}

	@Transactional
	public void handleInternal(UUID evidenceId, InputStream body, long contentLength) {
		handle(evidenceId, EvidenceUploaderType.INTERNAL, body, contentLength);
	}

	private void handle(UUID evidenceId, EvidenceUploaderType expectedUploader, InputStream body, long contentLength) {
		var user = currentUserService.requireCurrentUser();
		var evidence = evidenceRepository.findById(evidenceId)
				.orElseThrow(() -> Errors.notFound(Errors.EVIDENCE_NOT_FOUND));

		if (evidence.getUploaderType() != expectedUploader) {
			throw Errors.forbidden(Errors.EVIDENCE_UPLOAD_NOT_ALLOWED);
		}

		if (evidence.getUploadStatus() != EvidenceUploadStatus.PendingUpload) {
			throw Errors.forbidden(new ErrorItem("upload", "invalid_state", "Evidence is not pending upload"));
		}

		if (evidence.getUploadExpiresAt() != null && evidence.getUploadExpiresAt().isBefore(Instant.now())) {
			throw Errors.forbidden(new ErrorItem("upload", "expired", "Upload URL has expired"));
		}

		uploadPolicy.requireInitiator(user, evidence.getUploadedByUserId());

		if (expectedUploader == EvidenceUploaderType.CITIZEN) {
			uploadPolicy.requireCitizenUploadCase(user, evidence.getCaseId());
		} else {
			uploadPolicy.requireInternalUploadCase(user, evidence.getCaseId());
		}

		if (contentLength > 0 && evidence.getFileSize() > 0 && contentLength != evidence.getFileSize()) {
			throw Errors.badRequest(new ErrorItem("upload", "size_mismatch", "Content-Length does not match declared file size"));
		}

		storageService.writeObject(evidence.getStorageKey(), body, contentLength);
	}
}
