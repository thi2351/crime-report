package com.crime_report.modules.reportCase.webModels;

import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.modules.reportCase.domain.RoutingType;

public record RoutingTargetOptionResponse(
		PoliceUnitSummaryResponse unit,
		RoutingType routingType) {

	public static RoutingTargetOptionResponse from(PoliceUnitRow unit, RoutingType routingType) {
		return new RoutingTargetOptionResponse(PoliceUnitSummaryResponse.from(unit), routingType);
	}
}
