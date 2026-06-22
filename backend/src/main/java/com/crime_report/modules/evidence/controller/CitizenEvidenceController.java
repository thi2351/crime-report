package com.crime_report.modules.evidence.controller;

import com.crime_report.modules.evidence.business.command.CancelPendingUploadsHandler;
import com.crime_report.modules.evidence.business.command.ConfirmEvidenceUploadCommand;
import com.crime_report.modules.evidence.business.command.ConfirmEvidenceUploadHandler;
import com.crime_report.modules.evidence.business.command.InitiateCitizenEvidenceUploadHandler;
import com.crime_report.modules.evidence.business.command.UploadEvidenceContentHandler;
import com.crime_report.modules.evidence.business.query.GetCitizenEvidenceContentHandler;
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
import java.util.UUID;

/**
 * HTTP gate: {@code SecurityConfig} requires role {@code CITIZEN} for {@code /api/citizen/**}.
 * Fine-grained {@code @PreAuthorize} is enforced on handlers; documented per endpoint below.
 */
@RestController
@RequestMapping("/api/citizen/evidences")
public class CitizenEvidenceController {

	private final ConfirmEvidenceUploadHandler confirmHandler;
	private final CancelPendingUploadsHandler cancelPendingUploadsHandler;
	private final InitiateCitizenEvidenceUploadHandler initiateUploadHandler;
	private final UploadEvidenceContentHandler uploadContentHandler;
	private final GetCitizenEvidenceContentHandler getContentHandler;

	public CitizenEvidenceController(
			ConfirmEvidenceUploadHandler confirmHandler,
			CancelPendingUploadsHandler cancelPendingUploadsHandler,
			InitiateCitizenEvidenceUploadHandler initiateUploadHandler,
			UploadEvidenceContentHandler uploadContentHandler,
			GetCitizenEvidenceContentHandler getContentHandler) {
		this.confirmHandler = confirmHandler;
		this.cancelPendingUploadsHandler = cancelPendingUploadsHandler;
		this.initiateUploadHandler = initiateUploadHandler;
		this.uploadContentHandler = uploadContentHandler;
		this.getContentHandler = getContentHandler;
	}

	/** PreAuthorize (handler): {@code hasAuthority('evidence:cancel_pending_own')} — {@link CancelPendingUploadsHandler} */
	@PostMapping("/cancel-pending-uploads")
	public CancelPendingUploadsResponse cancelPendingUploads(
			@Valid @RequestBody CancelPendingUploadsRequest request) {
		int count = cancelPendingUploadsHandler.handle(request.toCommand());
		return new CancelPendingUploadsResponse(count);
	}

	/** PreAuthorize (handler): {@code hasAuthority('evidence:cancel_pending_own')} — {@link CancelPendingUploadsHandler} */
	@PostMapping("/by-case/{caseCode}/cancel-pending-uploads")
	public CancelPendingUploadsResponse cancelPendingUploadsByCaseCode(
			@PathVariable String caseCode,
			@RequestBody(required = false) CancelPendingUploadsByCaseCodeRequest request) {
		List<UUID> evidenceIds = request != null ? request.evidenceIds() : null;
		int count = cancelPendingUploadsHandler.cancelByCaseCode(caseCode, evidenceIds);
		return new CancelPendingUploadsResponse(count);
	}

	/** PreAuthorize (handler): {@code hasAuthority('evidence:cancel_pending_own')} — {@link CancelPendingUploadsHandler} */
	@PostMapping("/{evidenceId}/cancel")
	public CancelEvidenceUploadResponse cancelEvidence(@PathVariable UUID evidenceId) {
		return CancelEvidenceUploadResponse.from(
				cancelPendingUploadsHandler.cancelSingle(evidenceId));
	}

	/** PreAuthorize (handler): {@code hasAuthority('evidence:confirm_own')} — {@link ConfirmEvidenceUploadHandler} */
	@PostMapping("/{evidenceId}/confirm-upload")
	public ConfirmEvidenceUploadResponse confirmUpload(@PathVariable UUID evidenceId) {
		return ConfirmEvidenceUploadResponse.from(
				confirmHandler.handle(new ConfirmEvidenceUploadCommand(evidenceId)));
	}

	/** PreAuthorize (handler): {@code hasAuthority('evidence:upload_own')} — {@link InitiateCitizenEvidenceUploadHandler} */
	@PostMapping("/by-case/{caseCode}/initiate")
	public InitiateEvidenceUploadResponse initiateUpload(
			@PathVariable String caseCode,
			@Valid @RequestBody InitiateEvidenceUploadRequest request) {
		return initiateUploadHandler.handle(caseCode, request);
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:read_own')} — {@link GetCitizenEvidenceContentHandler} */
	@GetMapping("/{evidenceId}/content")
	public ResponseEntity<StreamingResponseBody> viewContent(@PathVariable UUID evidenceId) {
		var result = getContentHandler.handle(evidenceId);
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

	/** Authenticated PUT — JWT required; {@link UploadEvidenceContentHandler#handleCitizen} */
	@PutMapping("/{evidenceId}/content")
	public ResponseEntity<Void> uploadContent(
			@PathVariable UUID evidenceId,
			HttpServletRequest request) throws IOException {
		long contentLength = request.getContentLengthLong();
		if (contentLength < 0) {
			contentLength = 0;
		}
		uploadContentHandler.handleCitizen(evidenceId, request.getInputStream(), contentLength);
		return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
	}
}
