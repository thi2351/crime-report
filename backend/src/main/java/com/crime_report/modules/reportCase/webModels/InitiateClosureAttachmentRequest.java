package com.crime_report.modules.reportCase.webModels;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record InitiateClosureAttachmentRequest(
		@NotBlank String fileName,
		@NotBlank String mimeType,
		@Positive long fileSize) {
}
