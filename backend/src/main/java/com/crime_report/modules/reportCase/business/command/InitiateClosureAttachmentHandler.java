package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import com.crime_report.modules.evidence.service.EvidenceUploadValidationService;
import com.crime_report.modules.evidence.service.StoredUploadService;
import com.crime_report.modules.reportCase.docEntities.repository.ClosureAttachmentJdbcRepository;
import com.crime_report.modules.reportCase.domain.ClosureAttachmentUploadStatus;
import com.crime_report.modules.reportCase.service.ClosureCasePolicy;
import com.crime_report.modules.reportCase.webModels.InitiateClosureAttachmentRequest;
import com.crime_report.modules.reportCase.webModels.InitiateClosureAttachmentResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class InitiateClosureAttachmentHandler {

	private final CurrentUserService currentUserService;
	private final ClosureCasePolicy closureCasePolicy;
	private final ClosureAttachmentJdbcRepository attachmentRepository;
	private final StoredUploadService storedUploadService;
	private final EvidenceUploadValidationService validationService;

	public InitiateClosureAttachmentHandler(
			CurrentUserService currentUserService,
			ClosureCasePolicy closureCasePolicy,
			ClosureAttachmentJdbcRepository attachmentRepository,
			StoredUploadService storedUploadService,
			EvidenceUploadValidationService validationService) {
		this.currentUserService = currentUserService;
		this.closureCasePolicy = closureCasePolicy;
		this.attachmentRepository = attachmentRepository;
		this.storedUploadService = storedUploadService;
		this.validationService = validationService;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status')")
	public InitiateClosureAttachmentResponse handle(UUID caseId, InitiateClosureAttachmentRequest request) {
		var user = currentUserService.requireCurrentUser();
		closureCasePolicy.requireOpenCaseForClosure(user, caseId);

		var metadata = new EvidenceUploadOrchestrator.EvidenceFileMetadata(
				request.fileName(), request.mimeType(), request.fileSize());
		validationService.validateFiles(List.of(metadata));

		Instant now = Instant.now();
		UUID attachmentId = UUID.randomUUID();
		var upload = storedUploadService.prepare(
				"cases/" + caseId + "/closure/"
						+ EvidenceStorageService.storageObjectName(attachmentId, request.fileName()),
				"/api/internal/closure-attachments/" + attachmentId + "/content",
				now);

		attachmentRepository.insert(
				attachmentId,
				caseId,
				user.id(),
				request.fileName(),
				request.mimeType(),
				request.fileSize(),
				upload.storageBucket(),
				upload.storageKey(),
				ClosureAttachmentUploadStatus.PendingUpload,
				upload.expiresAt(),
				now);

		return new InitiateClosureAttachmentResponse(attachmentId, upload.uploadUrl());
	}
}
