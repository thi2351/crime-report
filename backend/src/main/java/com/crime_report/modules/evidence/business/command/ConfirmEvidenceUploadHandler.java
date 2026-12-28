package com.crime_report.modules.evidence.business.command;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.reportCase.lifecycle.CaseAccessPolicy;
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
public class ConfirmEvidenceUploadHandler {

	private final EvidenceFileJpaRepository evidenceRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final CaseEvidenceUploadPolicy uploadPolicy;
	private final EvidenceUploadConfirmationService confirmationService;
	private final CaseActivityRecorder activityRecorder;

	public ConfirmEvidenceUploadHandler(
			EvidenceFileJpaRepository evidenceRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			CaseEvidenceUploadPolicy uploadPolicy,
			EvidenceUploadConfirmationService confirmationService,
			CaseActivityRecorder activityRecorder) {
		this.evidenceRepository = evidenceRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.uploadPolicy = uploadPolicy;
		this.confirmationService = confirmationService;
		this.activityRecorder = activityRecorder;
	}

	@Transactional
	public ConfirmEvidenceUploadResult handle(ConfirmEvidenceUploadCommand command) {
		var user = currentUserService.requireCurrentUser();
		var evidence = evidenceRepository.requireByFriendlyEvidenceId(command.friendlyEvidenceId());

		if (evidence.getUploaderType() != EvidenceUploaderType.CITIZEN) {
			throw Errors.forbidden(EvidenceErrors.EVIDENCE_UPLOAD_NOT_ALLOWED);
		}

		caseAccessPolicy.requireCaseOwner(user, evidence.getCaseId());
		uploadPolicy.requireCitizenUploadCase(user, evidence.getCaseId());
		uploadPolicy.requireInitiator(user, evidence.getUploadedByUserId());

		Instant now = confirmationService.confirm(evidence);

		activityRecorder.recordEvidenceAddedByCitizen(
				evidence.getCaseId(),
				user.id(),
				evidence.getFileName(),
				evidence.isVisibleToCitizen(),
				now);

		return new ConfirmEvidenceUploadResult(evidence.getFriendlyEvidenceId(), evidence.getUploadStatus(), now);
	}
}
