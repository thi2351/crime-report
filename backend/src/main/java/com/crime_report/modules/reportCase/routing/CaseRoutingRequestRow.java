package com.crime_report.modules.reportCase.routing;

import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import java.time.Instant;
import java.util.UUID;

public record CaseRoutingRequestRow(
		UUID id,
		UUID caseId,
		RoutingType routingType,
		RoutingRequestStatus status,
		UUID fromUnitId,
		UUID toUnitId,
		String toUnitProvinceCode,
		UUID initiatedByUserId,
		String reason,
		InternalCaseStatus caseStatusBefore,
		UUID resolvedByUserId,
		Instant resolvedAt,
		Instant createdAt,
		String caseCode,
		String fromUnitName,
		String toUnitName) {

	public CaseRoutingRequestRow withoutDisplayFields() {
		return new CaseRoutingRequestRow(
			id,
			caseId,
			routingType,
			status,
			fromUnitId,
			toUnitId,
			toUnitProvinceCode,
			initiatedByUserId,
			reason,
			caseStatusBefore,
			resolvedByUserId,
			resolvedAt,
			createdAt,
			caseCode,
			null,
			null
		);
	}
}
