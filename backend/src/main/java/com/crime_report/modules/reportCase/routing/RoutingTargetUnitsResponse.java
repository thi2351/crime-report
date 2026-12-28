package com.crime_report.modules.reportCase.routing;

import com.crime_report.modules.reportCase.unit.PoliceUnitSummaryResponse;
import java.util.List;

public record RoutingTargetUnitsResponse(
		List<RoutingTargetOptionResponse> targets,
		List<PoliceUnitSummaryResponse> recommendedInvestigationUnits) {
}
