package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.docEntities.EvidenceFileEntity;
import com.crime_report.modules.evidence.docEntities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CancelPendingUploadsHandler {

	private final EvidenceFileJpaRepository evidenceRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;

	public CancelPendingUploadsHandler(
			EvidenceFileJpaRepository evidenceRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy) {
		this.evidenceRepository = evidenceRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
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
			if (command.evidenceIds() != null
					&& !command.evidenceIds().isEmpty()
					&& !command.evidenceIds().contains(evidence.getId())) {
				continue;
			}
			evidence.setUploadStatus(EvidenceUploadStatus.Expired);
			evidence.setUpdatedAt(now);
			evidenceRepository.save(evidence);
			cancelled++;
		}
		return cancelled;
	}
}
