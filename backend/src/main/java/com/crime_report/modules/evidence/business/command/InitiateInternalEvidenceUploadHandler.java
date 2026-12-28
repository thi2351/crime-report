package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import com.crime_report.modules.evidence.service.InitiateEvidenceAppendCommand;
import com.crime_report.modules.evidence.webmodels.InitiateEvidenceUploadResponse;
import com.crime_report.modules.evidence.webmodels.InitiateInternalEvidenceUploadRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class InitiateInternalEvidenceUploadHandler {

	private final CurrentUserService currentUserService;
	private final EvidenceUploadOrchestrator uploadOrchestrator;

	public InitiateInternalEvidenceUploadHandler(
			CurrentUserService currentUserService,
			EvidenceUploadOrchestrator uploadOrchestrator) {
		this.currentUserService = currentUserService;
		this.uploadOrchestrator = uploadOrchestrator;
	}

	@Transactional
	public InitiateEvidenceUploadResponse handle(UUID caseId, InitiateInternalEvidenceUploadRequest request) {
		var user = currentUserService.requireCurrentUser();
		var urls = uploadOrchestrator.initiateAppend(new InitiateEvidenceAppendCommand(
				user,
				null,
				caseId,
				EvidenceUploaderType.INTERNAL,
				request.visibleToCitizen(),
				request.toMetadata()));
		return InitiateEvidenceUploadResponse.from(urls);
	}
}
