package com.crime_report.modules.reportCase.webModels;

public record NormalizedLocationResponse(
		String provinceCode,
		String wardCode,
		String addressText) {
}
