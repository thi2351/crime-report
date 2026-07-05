package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.config.EvidenceUploadLimitsProperties;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import com.crime_report.modules.evidence.service.EvidenceUploadValidationService;
import com.crime_report.modules.reportCase.docEntities.repository.ClosureAttachmentJdbcRepository;
import com.crime_report.modules.reportCase.domain.ClosureAttachmentUploadStatus;
import com.crime_report.modules.reportCase.service.ClosureCasePolicy;
import com.crime_report.modules.reportCase.webModels.InitiateClosureAttachmentRequest;
import com.crime_report.modules.reportCase.webModels.InitiateClosureAttachmentResponse;
import com.crime_report.shared.exception.EvidenceErrors;
import com.crime_report.shared.exception.Errors;
import org.springframework.beans.factory.annotation.Value;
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
	private final EvidenceStorageService storageService;
	private final EvidenceUploadValidationService validationService;
	private final String publicBaseUrl;
	private final int uploadTtlHours;

	public InitiateClosureAttachmentHandler(
			CurrentUserService currentUserService,
			ClosureCasePolicy closureCasePolicy,
			ClosureAttachmentJdbcRepository attachmentRepository,
			EvidenceStorageService storageService,
			EvidenceUploadValidationService validationService,
			@Value("${app.evidence.storage.local.public-base-url:}") String publicBaseUrl,
			@Value("${app.evidence.upload-ttl-hours:24}") int uploadTtlHours) {
		this.currentUserService = currentUserService;
		this.closureCasePolicy = closureCasePolicy;
		this.attachmentRepository = attachmentRepository;
		this.storageService = storageService;
		this.validationService = validationService;
		this.publicBaseUrl = publicBaseUrl;
		this.uploadTtlHours = uploadTtlHours;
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
		String storageKey = "cases/" + caseId + "/closure/" + attachmentId + "_"
				+ request.fileName().replace('\\', '_').replace('/', '_');
		String uploadPath = "/api/internal/closure-attachments/" + attachmentId + "/content";
		String uploadUrl = publicBaseUrl == null || publicBaseUrl.isBlank()
				? uploadPath
				: publicBaseUrl.replaceAll("/$", "") + uploadPath;

		attachmentRepository.insert(
				attachmentId,
				caseId,
				user.id(),
				request.fileName(),
				request.mimeType(),
				request.fileSize(),
				storageService.bucket(),
				storageKey,
				ClosureAttachmentUploadStatus.PendingUpload,
				now.plusSeconds(uploadTtlHours * 3600L),
				now);

		return new InitiateClosureAttachmentResponse(attachmentId, uploadUrl);
	}
}
