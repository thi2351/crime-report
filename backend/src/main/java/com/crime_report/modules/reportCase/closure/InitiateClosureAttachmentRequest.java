package com.crime_report.modules.reportCase.closure;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record InitiateClosureAttachmentRequest(
		@NotBlank String fileName,
		@NotBlank String mimeType,
		@Positive long fileSize) {
}
