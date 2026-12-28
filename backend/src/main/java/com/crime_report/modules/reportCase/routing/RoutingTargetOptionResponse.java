package com.crime_report.modules.reportCase.routing;

import com.crime_report.modules.reportCase.unit.PoliceUnitSummaryResponse;
import com.crime_report.modules.reportCase.unit.PoliceUnitRow;
import com.crime_report.modules.reportCase.routing.RoutingType;

public record RoutingTargetOptionResponse(
		PoliceUnitSummaryResponse unit,
		RoutingType routingType) {

	public static RoutingTargetOptionResponse from(PoliceUnitRow unit, RoutingType routingType) {
		return new RoutingTargetOptionResponse(PoliceUnitSummaryResponse.from(unit), routingType);
	}
}
