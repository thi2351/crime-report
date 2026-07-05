package com.crime_report.modules.reportCase.domain;

import java.util.UUID;

public record PoliceUnitRow(
		UUID id,
		String code,
		String name,
		UnitLevel unitLevel,
		UnitType unitType,
		UUID parentUnitId,
		String provinceCode,
		String wardCode) {
}
