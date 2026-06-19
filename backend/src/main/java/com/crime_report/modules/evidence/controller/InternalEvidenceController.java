package com.crime_report.modules.evidence.controller;

import com.crime_report.modules.evidence.business.command.InitiateInternalEvidenceUploadHandler;
import com.crime_report.modules.evidence.business.command.UploadEvidenceContentHandler;
import com.crime_report.modules.evidence.webModels.InitiateEvidenceUploadResponse;
import com.crime_report.modules.evidence.webModels.InitiateInternalEvidenceUploadRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/internal/evidences")
public class InternalEvidenceController {

	private final InitiateInternalEvidenceUploadHandler initiateUploadHandler;
	private final UploadEvidenceContentHandler uploadContentHandler;

	public InternalEvidenceController(
			InitiateInternalEvidenceUploadHandler initiateUploadHandler,
			UploadEvidenceContentHandler uploadContentHandler) {
		this.initiateUploadHandler = initiateUploadHandler;
		this.uploadContentHandler = uploadContentHandler;
	}

	/** PreAuthorize (handler): {@code hasAuthority('evidence:upload_assigned')} */
	@PostMapping("/by-case/{caseId}/initiate")
	public InitiateEvidenceUploadResponse initiateUpload(
			@PathVariable UUID caseId,
			@Valid @RequestBody InitiateInternalEvidenceUploadRequest request) {
		return initiateUploadHandler.handle(caseId, request);
	}

	/** Authenticated PUT — JWT required; {@link UploadEvidenceContentHandler#handleInternal} */
	@PutMapping("/{evidenceId}/content")
	public ResponseEntity<Void> uploadContent(
			@PathVariable UUID evidenceId,
			HttpServletRequest request) throws IOException {
		long contentLength = request.getContentLengthLong();
		if (contentLength < 0) {
			contentLength = 0;
		}
		uploadContentHandler.handleInternal(evidenceId, request.getInputStream(), contentLength);
		return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
	}
}
