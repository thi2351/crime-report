package com.crime_report.modules.reportCase.webModels;

import java.util.UUID;

public record PoliceUnitSummaryResponse(
		UUID id,
		String code,
		String name,
		String unitType,
		String provinceCode,
		String wardCode) {
}
