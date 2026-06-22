package com.crime_report.modules.evidence.business.query;

import com.crime_report.modules.evidence.service.StoredObjectContent;

public record GetCitizenEvidenceContentResult(
		String fileName,
		String mimeType,
		long contentLength,
		StoredObjectContent content) {
}
