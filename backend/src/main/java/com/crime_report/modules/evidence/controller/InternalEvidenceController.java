package com.crime_report.modules.evidence.controller;

import com.crime_report.modules.evidence.business.command.ConfirmEvidenceUploadCommand;
import com.crime_report.modules.evidence.business.command.ConfirmInternalEvidenceUploadHandler;
import com.crime_report.modules.evidence.business.command.InitiateInternalEvidenceUploadHandler;
import com.crime_report.modules.evidence.business.command.UploadEvidenceContentHandler;
import com.crime_report.modules.evidence.business.query.GetEvidenceContentHandler;
import com.crime_report.modules.evidence.webModels.ConfirmEvidenceUploadResponse;
import com.crime_report.modules.evidence.webModels.InitiateEvidenceUploadResponse;
import com.crime_report.modules.evidence.webModels.InitiateInternalEvidenceUploadRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@RestController
@RequestMapping("/api/internal/evidences")
public class InternalEvidenceController {

	private final InitiateInternalEvidenceUploadHandler initiateUploadHandler;
	private final ConfirmInternalEvidenceUploadHandler confirmUploadHandler;
	private final UploadEvidenceContentHandler uploadContentHandler;
	private final GetEvidenceContentHandler getContentHandler;

	public InternalEvidenceController(
			InitiateInternalEvidenceUploadHandler initiateUploadHandler,
			ConfirmInternalEvidenceUploadHandler confirmUploadHandler,
			UploadEvidenceContentHandler uploadContentHandler,
			GetEvidenceContentHandler getContentHandler) {
		this.initiateUploadHandler = initiateUploadHandler;
		this.confirmUploadHandler = confirmUploadHandler;
		this.uploadContentHandler = uploadContentHandler;
		this.getContentHandler = getContentHandler;
	}

	/** PreAuthorize (handler): {@code hasAuthority('evidence:upload_assigned')} */
	@PostMapping("/by-case/{caseId}/initiate")
	public InitiateEvidenceUploadResponse initiateUpload(
			@PathVariable UUID caseId,
			@Valid @RequestBody InitiateInternalEvidenceUploadRequest request) {
		return initiateUploadHandler.handle(caseId, request);
	}

	/** PreAuthorize (handler): {@code report_case:read_own or report_case:read} — {@link GetEvidenceContentHandler} */
	@GetMapping("/{evidenceId}/content")
	public ResponseEntity<StreamingResponseBody> viewContent(@PathVariable UUID evidenceId) {
		var result = getContentHandler.handle(evidenceId);
		MediaType mediaType = parseSafeMediaType(result.mimeType());
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(mediaType);
		headers.setContentDisposition(ContentDisposition.inline()
				.filename(result.fileName(), StandardCharsets.UTF_8)
				.build());
		if (result.contentLength() > 0) {
			headers.setContentLength(result.contentLength());
		}
		return ResponseEntity.ok()
				.headers(headers)
				.body(out -> {
					try (var in = result.content().inputStream()) {
						in.transferTo(out);
					}
				});
	}

	/** PreAuthorize (handler): {@code hasAuthority('evidence:upload_assigned')} */
	@PostMapping("/{evidenceId}/confirm-upload")
	public ConfirmEvidenceUploadResponse confirmUpload(@PathVariable UUID evidenceId) {
		return ConfirmEvidenceUploadResponse.from(
				confirmUploadHandler.handle(new ConfirmEvidenceUploadCommand(evidenceId)));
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

	private static MediaType parseSafeMediaType(String mimeType) {
		if (mimeType == null || mimeType.isBlank()) {
			return MediaType.APPLICATION_OCTET_STREAM;
		}
		try {
			return MediaType.parseMediaType(mimeType);
		}
		catch (Exception ex) {
			return MediaType.APPLICATION_OCTET_STREAM;
		}
	}
}
