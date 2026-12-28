package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.service.StoredUploadService;
import com.crime_report.modules.reportCase.docEntities.repository.ClosureAttachmentJdbcRepository;
import com.crime_report.modules.reportCase.domain.ClosureAttachmentUploadStatus;
import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.UUID;

@Service
public class UploadClosureAttachmentContentHandler {

	private static final ErrorItem INVALID_STATE =
			new ErrorItem("upload", "invalid_state", "Closure attachment is not pending upload");

	private final ClosureAttachmentJdbcRepository attachmentRepository;
	private final CurrentUserService currentUserService;
	private final StoredUploadService storedUploadService;

	public UploadClosureAttachmentContentHandler(
			ClosureAttachmentJdbcRepository attachmentRepository,
			CurrentUserService currentUserService,
			StoredUploadService storedUploadService) {
		this.attachmentRepository = attachmentRepository;
		this.currentUserService = currentUserService;
		this.storedUploadService = storedUploadService;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status')")
	public void handle(UUID attachmentId, InputStream body, long contentLength) {
		var user = currentUserService.requireCurrentUser();
		var attachment = attachmentRepository.requireById(attachmentId);

		if (!attachment.uploadedBy().equals(user.id())) {
			throw Errors.forbidden(ReportCaseErrors.CLOSURE_ATTACHMENT_NOT_FOUND);
		}
		if (attachment.uploadStatus() != ClosureAttachmentUploadStatus.PendingUpload) {
			throw Errors.forbidden(INVALID_STATE);
		}

		storedUploadService.writeContent(
				attachment.storageKey(), attachment.uploadExpiresAt(), attachment.fileSize(), body, contentLength);
	}
}
