package com.crime_report.modules.dispatch.business.query;

import java.time.Instant;
import java.util.UUID;

public record GetDispatchMatrixQuery(UUID unitId, Instant at) {
}
