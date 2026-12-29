package com.crime_report.modules.reportCase.closure;

import com.crime_report.modules.reportCase.closure.ConfirmClosureAttachmentHandler;
import com.crime_report.modules.reportCase.closure.UploadClosureAttachmentContentHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/internal/closure-attachments")
public class InternalClosureAttachmentController {

	private final UploadClosureAttachmentContentHandler uploadHandler;
	private final ConfirmClosureAttachmentHandler confirmHandler;

	public InternalClosureAttachmentController(
			UploadClosureAttachmentContentHandler uploadHandler,
			ConfirmClosureAttachmentHandler confirmHandler) {
		this.uploadHandler = uploadHandler;
		this.confirmHandler = confirmHandler;
	}

	@PreAuthorize("hasAuthority('report_case:change_status')")
	@PutMapping("/{attachmentId}/content")
	public ResponseEntity<Void> uploadContent(
			@PathVariable UUID attachmentId,
			HttpServletRequest request) throws IOException {
		long contentLength = request.getContentLengthLong();
		if (contentLength < 0) {
			contentLength = 0;
		}
		uploadHandler.handle(attachmentId, request.getInputStream(), contentLength);
		return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
	}

	@PreAuthorize("hasAuthority('report_case:change_status')")
	@PostMapping("/{attachmentId}/confirm-upload")
	public ResponseEntity<Void> confirmUpload(@PathVariable UUID attachmentId) {
		confirmHandler.handle(attachmentId);
		return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
	}
}
