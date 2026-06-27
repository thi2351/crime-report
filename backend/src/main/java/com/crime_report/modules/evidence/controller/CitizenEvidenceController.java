package com.crime_report.modules.evidence.controller;

import com.crime_report.modules.evidence.business.command.CancelPendingUploadsHandler;
import com.crime_report.modules.evidence.business.command.ConfirmEvidenceUploadCommand;
import com.crime_report.modules.evidence.business.command.ConfirmEvidenceUploadHandler;
import com.crime_report.modules.evidence.business.command.InitiateCitizenEvidenceUploadHandler;
import com.crime_report.modules.evidence.business.command.UploadEvidenceContentHandler;
import com.crime_report.modules.evidence.business.query.GetEvidenceContentHandler;
import com.crime_report.modules.evidence.webModels.CancelEvidenceUploadResponse;
import com.crime_report.modules.evidence.webModels.CancelPendingUploadsByCaseCodeRequest;
import com.crime_report.modules.evidence.webModels.CancelPendingUploadsRequest;
import com.crime_report.modules.evidence.webModels.CancelPendingUploadsResponse;
import com.crime_report.modules.evidence.webModels.ConfirmEvidenceUploadResponse;
import com.crime_report.modules.evidence.webModels.InitiateEvidenceUploadRequest;
import com.crime_report.modules.evidence.webModels.InitiateEvidenceUploadResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
import java.util.List;

/**
 * Citizen evidence HTTP API.
 * <p>
 * {@code @PreAuthorize} lives here at the HTTP boundary. Handlers enforce ownership and case rules only.
 */
@RestController
@RequestMapping("/api/citizen/evidences")
public class CitizenEvidenceController {

	private final ConfirmEvidenceUploadHandler confirmHandler;
	private final CancelPendingUploadsHandler cancelPendingUploadsHandler;
	private final InitiateCitizenEvidenceUploadHandler initiateUploadHandler;
	private final UploadEvidenceContentHandler uploadContentHandler;
	private final GetEvidenceContentHandler getContentHandler;

	public CitizenEvidenceController(
			ConfirmEvidenceUploadHandler confirmHandler,
			CancelPendingUploadsHandler cancelPendingUploadsHandler,
			InitiateCitizenEvidenceUploadHandler initiateUploadHandler,
			UploadEvidenceContentHandler uploadContentHandler,
			GetEvidenceContentHandler getContentHandler) {
		this.confirmHandler = confirmHandler;
		this.cancelPendingUploadsHandler = cancelPendingUploadsHandler;
		this.initiateUploadHandler = initiateUploadHandler;
		this.uploadContentHandler = uploadContentHandler;
		this.getContentHandler = getContentHandler;
	}

	@PreAuthorize("hasAuthority('evidence:cancel_pending_own')")
	@PostMapping("/cancel-pending-uploads")
	public CancelPendingUploadsResponse cancelPendingUploads(
			@Valid @RequestBody CancelPendingUploadsRequest request) {
		int count = cancelPendingUploadsHandler.handle(request.toCommand());
		return new CancelPendingUploadsResponse(count);
	}

	@PreAuthorize("hasAuthority('evidence:cancel_pending_own')")
	@PostMapping("/by-case/{caseCode}/cancel-pending-uploads")
	public CancelPendingUploadsResponse cancelPendingUploadsByCaseCode(
			@PathVariable String caseCode,
			@RequestBody(required = false) CancelPendingUploadsByCaseCodeRequest request) {
		List<String> friendlyEvidenceIds = request != null ? request.friendlyEvidenceIds() : null;
		int count = cancelPendingUploadsHandler.cancelByCaseCode(caseCode, friendlyEvidenceIds);
		return new CancelPendingUploadsResponse(count);
	}

	@PreAuthorize("hasAuthority('evidence:cancel_pending_own')")
	@PostMapping("/{friendlyEvidenceId}/cancel")
	public CancelEvidenceUploadResponse cancelEvidence(@PathVariable String friendlyEvidenceId) {
		return CancelEvidenceUploadResponse.from(
				cancelPendingUploadsHandler.cancelSingle(friendlyEvidenceId));
	}

	@PreAuthorize("hasAuthority('evidence:confirm_own')")
	@PostMapping("/{friendlyEvidenceId}/confirm-upload")
	public ConfirmEvidenceUploadResponse confirmUpload(@PathVariable String friendlyEvidenceId) {
		return ConfirmEvidenceUploadResponse.from(
				confirmHandler.handle(new ConfirmEvidenceUploadCommand(friendlyEvidenceId)));
	}

	@PreAuthorize("hasAuthority('evidence:upload_own')")
	@PostMapping("/by-case/{caseCode}/initiate")
	public InitiateEvidenceUploadResponse initiateUpload(
			@PathVariable String caseCode,
			@Valid @RequestBody InitiateEvidenceUploadRequest request) {
		return initiateUploadHandler.handle(caseCode, request);
	}

	@PreAuthorize("hasAuthority('report_case:read_own') or hasAuthority('report_case:read')")
	@GetMapping("/{friendlyEvidenceId}/content")
	public ResponseEntity<StreamingResponseBody> viewContent(@PathVariable String friendlyEvidenceId) {
		var result = getContentHandler.handle(friendlyEvidenceId);
		MediaType mediaType = MediaType.parseMediaType(
				result.mimeType() != null && !result.mimeType().isBlank()
						? result.mimeType()
						: MediaType.APPLICATION_OCTET_STREAM_VALUE);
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

	@PreAuthorize("hasAuthority('evidence:upload_own')")
	@PutMapping("/{friendlyEvidenceId}/content")
	public ResponseEntity<Void> uploadContent(
			@PathVariable String friendlyEvidenceId,
			HttpServletRequest request) throws IOException {
		long contentLength = request.getContentLengthLong();
		if (contentLength < 0) {
			contentLength = 0;
		}
		uploadContentHandler.handleCitizen(friendlyEvidenceId, request.getInputStream(), contentLength);
		return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
	}
}
