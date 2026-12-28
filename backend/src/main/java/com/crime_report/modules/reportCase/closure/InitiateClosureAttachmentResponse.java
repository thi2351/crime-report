package com.crime_report.modules.reportCase.closure;

import java.util.UUID;

public record InitiateClosureAttachmentResponse(
		UUID attachmentId,
		String uploadUrl) {
}
