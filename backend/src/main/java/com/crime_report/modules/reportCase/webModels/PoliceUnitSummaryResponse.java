package com.crime_report.modules.reportCase.webModels;

import java.util.UUID;

import com.crime_report.modules.reportCase.domain.PoliceUnitRow;

public record PoliceUnitSummaryResponse(
		UUID id,
		String code,
		String name,
		String unitType,
		String provinceCode,
		String wardCode) {

	public static PoliceUnitSummaryResponse from(PoliceUnitRow row) {
		return new PoliceUnitSummaryResponse(
				row.id(), row.code(), row.name(), row.unitType(), row.provinceCode(), row.wardCode());
	}
}
