package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.service.CaseEvidenceUploadPolicy;
import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import com.crime_report.modules.evidence.webModels.InitiateEvidenceUploadRequest;
import com.crime_report.modules.evidence.webModels.InitiateEvidenceUploadResponse;
import com.crime_report.modules.evidence.webModels.InitiateInternalEvidenceUploadRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class InitiateInternalEvidenceUploadHandler {

	private final CurrentUserService currentUserService;
	private final CaseEvidenceUploadPolicy uploadPolicy;
	private final EvidenceUploadOrchestrator uploadOrchestrator;

	public InitiateInternalEvidenceUploadHandler(
			CurrentUserService currentUserService,
			CaseEvidenceUploadPolicy uploadPolicy,
			EvidenceUploadOrchestrator uploadOrchestrator) {
		this.currentUserService = currentUserService;
		this.uploadPolicy = uploadPolicy;
		this.uploadOrchestrator = uploadOrchestrator;
	}

	@Transactional
	@PreAuthorize("hasAuthority('evidence:upload_assigned')")
	public InitiateEvidenceUploadResponse handle(UUID caseId, InitiateInternalEvidenceUploadRequest request) {
		var user = currentUserService.requireCurrentUser();
		uploadPolicy.requireInternalUploadCase(user, caseId);
		var urls = uploadOrchestrator.createPendingUploads(
				new EvidenceUploadOrchestrator.PendingUploadRequest(
						caseId,
						user.id(),
						EvidenceUploaderType.INTERNAL,
						request.visibleToCitizen(),
						request.toMetadata()));
		return InitiateEvidenceUploadResponse.from(urls);
	}
}
