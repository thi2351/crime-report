package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.docEntities.repository.EvidenceFileJpaRepository;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.job.JobPayload;
import com.crime_report.shared.job.JobQueue;
import com.crime_report.shared.job.JobType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConfirmEvidenceUploadHandler {

	private final EvidenceFileJpaRepository evidenceRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final JobQueue jobQueue;

	public ConfirmEvidenceUploadHandler(
			EvidenceFileJpaRepository evidenceRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			JobQueue jobQueue) {
		this.evidenceRepository = evidenceRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.jobQueue = jobQueue;
	}

	@Transactional
	@PreAuthorize("hasAuthority('evidence:confirm_own')")
	public void handle(ConfirmEvidenceUploadCommand command) {
		var user = currentUserService.requireCurrentUser();
		var evidence = evidenceRepository.findById(command.evidenceId())
				.orElseThrow(() -> Errors.notFound(Errors.EVIDENCE_NOT_FOUND));
		caseAccessPolicy.requireCaseOwner(user, evidence.getCaseId());

		// TODO: validate MinIO object exists, mark Uploaded
		jobQueue.enqueue(new JobPayload(JobType.RECONCILE_EVIDENCE_UPLOAD, command.evidenceId().toString(), null));
	}
}
