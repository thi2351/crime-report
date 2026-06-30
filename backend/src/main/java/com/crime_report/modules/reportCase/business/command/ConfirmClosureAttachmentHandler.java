package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.reportCase.docEntities.repository.ClosureAttachmentJdbcRepository;
import com.crime_report.modules.reportCase.domain.ClosureAttachmentUploadStatus;
import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class ConfirmClosureAttachmentHandler {

	private static final ErrorItem OBJECT_MISSING =
			new ErrorItem("closureAttachment", "object_missing", "Closure attachment file not found in storage");

	private static final ErrorItem INVALID_STATE =
			new ErrorItem("upload", "invalid_state", "Closure attachment is not pending upload");

	private final ClosureAttachmentJdbcRepository attachmentRepository;
	private final CurrentUserService currentUserService;
	private final EvidenceStorageService storageService;

	public ConfirmClosureAttachmentHandler(
			ClosureAttachmentJdbcRepository attachmentRepository,
			CurrentUserService currentUserService,
			EvidenceStorageService storageService) {
		this.attachmentRepository = attachmentRepository;
		this.currentUserService = currentUserService;
		this.storageService = storageService;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status')")
	public void handle(UUID attachmentId) {
		var user = currentUserService.requireCurrentUser();
		var attachment = attachmentRepository.requireById(attachmentId);

		if (!attachment.uploadedBy().equals(user.id())) {
			throw Errors.forbidden(ReportCaseErrors.CLOSURE_ATTACHMENT_NOT_FOUND);
		}
		if (attachment.uploadStatus() != ClosureAttachmentUploadStatus.PendingUpload) {
			throw Errors.forbidden(INVALID_STATE);
		}

		if (!storageService.objectExists(attachment.storageKey())) {
			throw Errors.badRequest(OBJECT_MISSING);
		}

		attachmentRepository.markUploaded(attachmentId, Instant.now());
	}

}
