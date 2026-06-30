package com.crime_report.modules.reportCase.webModels;

import java.util.UUID;

import com.crime_report.modules.reportCase.domain.InvestigationTargetScope;
import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.modules.reportCase.domain.UnitLevel;
import com.crime_report.modules.reportCase.domain.UnitType;
import com.crime_report.modules.reportCase.service.TransferTargetResolver.InvestigationTarget;

public record InvestigationTargetUnitResponse(
		UUID id,
		String code,
		String name,
		UnitLevel unitLevel,
		UnitType unitType,
		UUID parentUnitId,
		String provinceCode,
		String wardCode,
		InvestigationTargetScope scope) {

	public static InvestigationTargetUnitResponse from(InvestigationTarget target) {
		PoliceUnitRow row = target.unit();
		return new InvestigationTargetUnitResponse(
				row.id(),
				row.code(),
				row.name(),
				row.unitLevel(),
				row.unitType(),
				row.parentUnitId(),
				row.provinceCode(),
				row.wardCode(),
				target.scope());
	}
}
