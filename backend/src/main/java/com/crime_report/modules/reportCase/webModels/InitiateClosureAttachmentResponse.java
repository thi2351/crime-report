package com.crime_report.modules.reportCase.webModels;

import java.util.UUID;

public record InitiateClosureAttachmentResponse(
		UUID attachmentId,
		String uploadUrl) {
}
