package com.crime_report.modules.evidence.service;

import com.crime_report.modules.evidence.docentities.EvidenceFileEntity;
import com.crime_report.modules.evidence.docentities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import org.springframework.stereotype.Service;

import java.time.Instant;

/** Marks evidence as uploaded. Callers must authorize the user first. */
@Service
public class EvidenceUploadConfirmationService {

	private static final ErrorItem INVALID_STATE =
			new ErrorItem("upload", "invalid_state", "Evidence is not pending upload");

	private final EvidenceFileJpaRepository evidenceRepository;
	private final StoredUploadService storedUploadService;

	public EvidenceUploadConfirmationService(
			EvidenceFileJpaRepository evidenceRepository, StoredUploadService storedUploadService) {
		this.evidenceRepository = evidenceRepository;
		this.storedUploadService = storedUploadService;
	}

	/** @return the confirmation time */
	public Instant confirm(EvidenceFileEntity evidence) {
		if (evidence.getUploadStatus() == EvidenceUploadStatus.Uploaded) {
			storedUploadService.verify(evidence.getStorageKey(), evidence.getFileSize(), evidence.getMimeType());
			Instant confirmedAt = evidence.getConfirmedAt();
			if (confirmedAt != null) {
				return confirmedAt;
			}
			if (evidence.getUploadedAt() != null) {
				return evidence.getUploadedAt();
			}
			return Instant.now();
		}
		if (evidence.getUploadStatus() != EvidenceUploadStatus.PendingUpload) {
			throw Errors.forbidden(INVALID_STATE);
		}
		storedUploadService.verify(evidence.getStorageKey(), evidence.getFileSize(), evidence.getMimeType());

		Instant now = Instant.now();
		evidence.setUploadStatus(EvidenceUploadStatus.Uploaded);
		evidence.setConfirmedAt(now);
		evidence.setUploadedAt(now);
		evidence.setUpdatedAt(now);
		evidenceRepository.save(evidence);
		return now;
	}
}
