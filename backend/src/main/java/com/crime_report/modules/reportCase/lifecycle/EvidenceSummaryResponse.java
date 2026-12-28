package com.crime_report.modules.reportCase.lifecycle;

public record EvidenceSummaryResponse(
		int totalFiles,
		int pendingUpload,
		int uploaded,
		int expired) {
}
