package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import com.crime_report.modules.evidence.service.InitiateEvidenceAppendCommand;
import com.crime_report.modules.evidence.webModels.InitiateEvidenceUploadRequest;
import com.crime_report.modules.evidence.webModels.InitiateEvidenceUploadResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InitiateCitizenEvidenceUploadHandler {

	private final CurrentUserService currentUserService;
	private final EvidenceUploadOrchestrator uploadOrchestrator;

	public InitiateCitizenEvidenceUploadHandler(
			CurrentUserService currentUserService,
			EvidenceUploadOrchestrator uploadOrchestrator) {
		this.currentUserService = currentUserService;
		this.uploadOrchestrator = uploadOrchestrator;
	}

	@Transactional
	public InitiateEvidenceUploadResponse handle(String caseCode, InitiateEvidenceUploadRequest request) {
		var user = currentUserService.requireCurrentUser();
		var urls = uploadOrchestrator.initiateAppend(new InitiateEvidenceAppendCommand(
				user,
				caseCode,
				null,
				EvidenceUploaderType.CITIZEN,
				true,
				request.toMetadata()));
		return InitiateEvidenceUploadResponse.from(urls);
	}
}
