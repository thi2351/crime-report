package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.docEntities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.evidence.service.CaseEvidenceUploadPolicy;
import com.crime_report.modules.evidence.service.EvidenceStoredObjectVerificationService;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class ConfirmInternalEvidenceUploadHandler {

	private static final ErrorItem INVALID_STATE =
			new ErrorItem("upload", "invalid_state", "Evidence is not pending upload");

	private final EvidenceFileJpaRepository evidenceRepository;
	private final CurrentUserService currentUserService;
	private final CaseEvidenceUploadPolicy uploadPolicy;
	private final EvidenceStoredObjectVerificationService storedObjectVerificationService;
	private final CaseActivityRecorder activityRecorder;

	public ConfirmInternalEvidenceUploadHandler(
			EvidenceFileJpaRepository evidenceRepository,
			CurrentUserService currentUserService,
			CaseEvidenceUploadPolicy uploadPolicy,
			EvidenceStoredObjectVerificationService storedObjectVerificationService,
			CaseActivityRecorder activityRecorder) {
		this.evidenceRepository = evidenceRepository;
		this.currentUserService = currentUserService;
		this.uploadPolicy = uploadPolicy;
		this.storedObjectVerificationService = storedObjectVerificationService;
		this.activityRecorder = activityRecorder;
	}

	@Transactional
	@PreAuthorize("hasAuthority('evidence:upload_assigned')")
	public ConfirmEvidenceUploadResult handle(ConfirmEvidenceUploadCommand command) {
		var user = currentUserService.requireCurrentUser();
		var evidence = evidenceRepository.findById(command.evidenceId())
				.orElseThrow(() -> Errors.notFound(Errors.EVIDENCE_NOT_FOUND));

		if (evidence.getUploaderType() != EvidenceUploaderType.INTERNAL) {
			throw Errors.forbidden(Errors.EVIDENCE_UPLOAD_NOT_ALLOWED);
		}

		uploadPolicy.requireInternalUploadCase(user, evidence.getCaseId());
		uploadPolicy.requireInitiator(user, evidence.getUploadedByUserId());

		if (evidence.getUploadStatus() == EvidenceUploadStatus.Uploaded) {
			return new ConfirmEvidenceUploadResult(
					evidence.getId(),
					evidence.getUploadStatus(),
					evidence.getUploadedAt());
		}

		if (evidence.getUploadStatus() != EvidenceUploadStatus.PendingUpload) {
			throw Errors.forbidden(INVALID_STATE);
		}

		storedObjectVerificationService.verifyForConfirm(evidence);

		Instant now = Instant.now();
		evidence.setUploadStatus(EvidenceUploadStatus.Uploaded);
		evidence.setConfirmedAt(now);
		evidence.setUploadedAt(now);
		evidence.setUpdatedAt(now);
		evidenceRepository.save(evidence);

		activityRecorder.recordEvidenceUploadedByOfficer(evidence.getCaseId(), user, evidence.getFileName(), now);

		return new ConfirmEvidenceUploadResult(evidence.getId(), evidence.getUploadStatus(), now);
	}
}
