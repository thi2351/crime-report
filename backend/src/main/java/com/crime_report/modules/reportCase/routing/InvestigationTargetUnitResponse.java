package com.crime_report.modules.reportCase.routing;

import java.util.UUID;
import com.crime_report.modules.reportCase.routing.InvestigationTargetScope;
import com.crime_report.modules.reportCase.unit.PoliceUnitRow;
import com.crime_report.modules.reportCase.unit.UnitLevel;
import com.crime_report.modules.reportCase.unit.UnitType;
import com.crime_report.modules.reportCase.routing.TransferTargetResolver.InvestigationTarget;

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
