package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.docEntities.EvidenceFileEntity;
import com.crime_report.modules.evidence.docEntities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CancelPendingUploadsHandler {

	private static final Logger log = LoggerFactory.getLogger(CancelPendingUploadsHandler.class);

	private static final ErrorItem INVALID_STATE =
			new ErrorItem("upload", "invalid_state", "Evidence is not pending upload");

	private final EvidenceFileJpaRepository evidenceRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final EvidenceStorageService storageService;

	public CancelPendingUploadsHandler(
			EvidenceFileJpaRepository evidenceRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			ReportCaseJdbcRepository reportCaseRepository,
			EvidenceStorageService storageService) {
		this.evidenceRepository = evidenceRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.reportCaseRepository = reportCaseRepository;
		this.storageService = storageService;
	}

	@Transactional
	@PreAuthorize("hasAuthority('evidence:cancel_pending_own')")
	public int cancelByCaseCode(String caseCode, List<UUID> evidenceIds) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireByCaseCode(caseCode);
		caseAccessPolicy.requireCaseOwner(user, caseRow.id());
		return handle(new CancelPendingUploadsCommand(caseRow.id(), evidenceIds));
	}

	@Transactional
	@PreAuthorize("hasAuthority('evidence:cancel_pending_own')")
	public int handle(CancelPendingUploadsCommand command) {
		var user = currentUserService.requireCurrentUser();
		caseAccessPolicy.requireCaseOwner(user, command.caseId());

		List<EvidenceFileEntity> pending = evidenceRepository.findByCaseIdAndUploadStatus(
				command.caseId(), EvidenceUploadStatus.PendingUpload);

		Instant now = Instant.now();
		int cancelled = 0;
		for (EvidenceFileEntity evidence : pending) {
			if (!isEligibleForBatchCancel(user, evidence, command.evidenceIds())) {
				continue;
			}
			markCancelled(evidence, now);
			cancelled++;
		}
		return cancelled;
	}

	@Transactional
	@PreAuthorize("hasAuthority('evidence:cancel_pending_own')")
	public CancelEvidenceUploadResult cancelSingle(UUID evidenceId) {
		var user = currentUserService.requireCurrentUser();
		var evidence = evidenceRepository.findById(evidenceId)
				.orElseThrow(() -> Errors.notFound(Errors.EVIDENCE_NOT_FOUND));

		if (evidence.getUploaderType() != EvidenceUploaderType.CITIZEN) {
			throw Errors.forbidden(Errors.EVIDENCE_UPLOAD_NOT_ALLOWED);
		}

		caseAccessPolicy.requireCaseOwner(user, evidence.getCaseId());
		requireInitiator(user, evidence.getUploadedByUserId());

		if (evidence.getUploadStatus() != EvidenceUploadStatus.PendingUpload) {
			throw Errors.forbidden(INVALID_STATE);
		}

		Instant now = Instant.now();
		markCancelled(evidence, now);
		return new CancelEvidenceUploadResult(evidence.getId(), evidence.getUploadStatus());
	}

	private void markCancelled(EvidenceFileEntity evidence, Instant now) {
		deleteStorageBestEffort(evidence.getStorageKey());
		evidence.setUploadStatus(EvidenceUploadStatus.Expired);
		evidence.setUpdatedAt(now);
		evidenceRepository.save(evidence);
	}

	private void deleteStorageBestEffort(String storageKey) {
		try {
			if (storageService.objectExists(storageKey)) {
				storageService.deleteObject(storageKey);
			}
		} catch (RuntimeException ex) {
			log.warn("Failed to delete evidence object {} during cancel: {}", storageKey, ex.getMessage());
		}
	}

	private static boolean isEligibleForBatchCancel(
			com.crime_report.modules.auth.domain.CurrentUser user,
			EvidenceFileEntity evidence,
			List<UUID> evidenceIds) {
		return evidence.getUploaderType() == EvidenceUploaderType.CITIZEN
				&& isInitiator(user, evidence.getUploadedByUserId())
				&& (evidenceIds == null || evidenceIds.isEmpty() || evidenceIds.contains(evidence.getId()));
	}

	private static boolean isInitiator(
			com.crime_report.modules.auth.domain.CurrentUser user,
			UUID uploadedByUserId) {
		return uploadedByUserId != null && uploadedByUserId.equals(user.id());
	}

	private static void requireInitiator(
			com.crime_report.modules.auth.domain.CurrentUser user,
			UUID uploadedByUserId) {
		if (!isInitiator(user, uploadedByUserId)) {
			throw Errors.forbidden(Errors.EVIDENCE_UPLOAD_USER_MISMATCH);
		}
	}
}
