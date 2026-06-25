package com.crime_report.modules.reportCase.webModels;

import java.time.Instant;
import java.util.UUID;

import com.crime_report.modules.reportCase.domain.CaseRoutingRequestRow;
import com.crime_report.modules.reportCase.domain.RoutingType;

public record PendingRoutingRequestResponse(
		UUID routingRequestId,
		UUID caseId,
		String caseCode,
		RoutingType routingType,
		UUID fromUnitId,
		UUID toUnitId,
		String fromUnitName,
		String toUnitName,
		String reason,
		Instant initiatedAt) {

	public static PendingRoutingRequestResponse from(CaseRoutingRequestRow row) {
		return new PendingRoutingRequestResponse(
				row.id(),
				row.caseId(),
				row.caseCode(),
				row.routingType(),
				row.fromUnitId(),
				row.toUnitId(),
				row.fromUnitName(),
				row.toUnitName(),
				row.reason(),
				row.createdAt());
	}
}
