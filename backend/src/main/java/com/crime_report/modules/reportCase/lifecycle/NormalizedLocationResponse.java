package com.crime_report.modules.reportCase.lifecycle;

public record NormalizedLocationResponse(
		String provinceCode,
		String wardCode,
		String addressText) {
}
