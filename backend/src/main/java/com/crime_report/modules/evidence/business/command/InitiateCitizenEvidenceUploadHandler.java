package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.service.CaseEvidenceUploadPolicy;
import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import com.crime_report.modules.evidence.webModels.InitiateEvidenceUploadRequest;
import com.crime_report.modules.evidence.webModels.InitiateEvidenceUploadResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InitiateCitizenEvidenceUploadHandler {

	private final CurrentUserService currentUserService;
	private final CaseEvidenceUploadPolicy uploadPolicy;
	private final EvidenceUploadOrchestrator uploadOrchestrator;

	public InitiateCitizenEvidenceUploadHandler(
			CurrentUserService currentUserService,
			CaseEvidenceUploadPolicy uploadPolicy,
			EvidenceUploadOrchestrator uploadOrchestrator) {
		this.currentUserService = currentUserService;
		this.uploadPolicy = uploadPolicy;
		this.uploadOrchestrator = uploadOrchestrator;
	}

	@Transactional
	@PreAuthorize("hasAuthority('evidence:upload_own')")
	public InitiateEvidenceUploadResponse handle(String caseCode, InitiateEvidenceUploadRequest request) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = uploadPolicy.requireCitizenUploadCase(user, caseCode);
		var urls = uploadOrchestrator.createPendingUploads(
				new EvidenceUploadOrchestrator.PendingUploadRequest(
						caseRow.id(),
						user.id(),
						EvidenceUploaderType.CITIZEN,
						true,
						request.toMetadata()));
		return InitiateEvidenceUploadResponse.from(urls);
	}
}
