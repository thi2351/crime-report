package com.crime_report.modules.dispatch.webmodels;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DispatchMatrixResponse(
		UUID unitId,
		String unitName,
		Instant at,
		List<DispatchMatrixOfficerResponse> officers) {
}
