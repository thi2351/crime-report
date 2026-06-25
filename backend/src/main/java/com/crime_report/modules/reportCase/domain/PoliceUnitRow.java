package com.crime_report.modules.reportCase.domain;

import java.util.UUID;

public record PoliceUnitRow(
		UUID id,
		String code,
		String name,
		String unitType,
		String provinceCode,
		String wardCode) {
}
