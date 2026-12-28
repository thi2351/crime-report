package com.crime_report.modules.reportCase.unit;

import java.util.UUID;
import com.crime_report.modules.reportCase.unit.PoliceUnitRow;
import com.crime_report.modules.reportCase.unit.UnitLevel;
import com.crime_report.modules.reportCase.unit.UnitType;

public record PoliceUnitSummaryResponse(
		UUID id,
		String code,
		String name,
		UnitLevel unitLevel,
		UnitType unitType,
		UUID parentUnitId,
		String provinceCode,
		String wardCode) {

	public static PoliceUnitSummaryResponse from(PoliceUnitRow row) {
		return new PoliceUnitSummaryResponse(
				row.id(),
				row.code(),
				row.name(),
				row.unitLevel(),
				row.unitType(),
				row.parentUnitId(),
				row.provinceCode(),
				row.wardCode());
	}
}
