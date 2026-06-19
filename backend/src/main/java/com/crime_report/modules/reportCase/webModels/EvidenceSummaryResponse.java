package com.crime_report.modules.reportCase.webModels;

public record EvidenceSummaryResponse(
		int totalFiles,
		int pendingUpload,
		int uploaded,
		int expired) {
}
