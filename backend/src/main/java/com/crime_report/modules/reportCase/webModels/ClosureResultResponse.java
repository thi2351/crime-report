package com.crime_report.modules.reportCase.webModels;

public record ClosureResultResponse(
		String description,
		String fileName,
		boolean hasFile) {
}
