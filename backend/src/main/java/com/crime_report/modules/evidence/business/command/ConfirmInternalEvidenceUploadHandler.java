package com.crime_report.modules.evidence.business.command;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.docentities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.service.CaseEvidenceUploadPolicy;
import com.crime_report.modules.evidence.service.EvidenceUploadConfirmationService;
import com.crime_report.modules.reportCase.activity.CaseActivityRecorder;
import com.crime_report.shared.exception.Errors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class ConfirmInternalEvidenceUploadHandler {

	private final EvidenceFileJpaRepository evidenceRepository;
	private final CurrentUserService currentUserService;
	private final CaseEvidenceUploadPolicy uploadPolicy;
	private final EvidenceUploadConfirmationService confirmationService;
	private final CaseActivityRecorder activityRecorder;

	public ConfirmInternalEvidenceUploadHandler(
			EvidenceFileJpaRepository evidenceRepository,
			CurrentUserService currentUserService,
			CaseEvidenceUploadPolicy uploadPolicy,
			EvidenceUploadConfirmationService confirmationService,
			CaseActivityRecorder activityRecorder) {
		this.evidenceRepository = evidenceRepository;
		this.currentUserService = currentUserService;
		this.uploadPolicy = uploadPolicy;
		this.confirmationService = confirmationService;
		this.activityRecorder = activityRecorder;
	}

	@Transactional
	public ConfirmEvidenceUploadResult handle(ConfirmEvidenceUploadCommand command) {
		var user = currentUserService.requireCurrentUser();
		var evidence = evidenceRepository.requireByFriendlyEvidenceId(command.friendlyEvidenceId());

		if (evidence.getUploaderType() != EvidenceUploaderType.INTERNAL) {
			throw Errors.forbidden(EvidenceErrors.EVIDENCE_UPLOAD_NOT_ALLOWED);
		}

		uploadPolicy.requireInternalUploadCase(user, evidence.getCaseId());
		uploadPolicy.requireInitiator(user, evidence.getUploadedByUserId());

		Instant now = confirmationService.confirm(evidence);

		activityRecorder.recordEvidenceAddedByOfficer(
				evidence.getCaseId(),
				user,
				evidence.getFileName(),
				evidence.getUploaderType().name(),
				evidence.isVisibleToCitizen(),
				now);

		return new ConfirmEvidenceUploadResult(evidence.getFriendlyEvidenceId(), evidence.getUploadStatus(), now);
	}
}
