package com.crime_report.modules.reportCase.domain;

import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;

import java.time.Instant;
import java.util.UUID;

/**
 * Officer-facing list filters from query params. Jurisdiction is enforced separately via JWT ABAC.
 */
public record InternalReportCaseListFilter(
		InternalCaseStatus status,
		UrgencyLevel urgencyLevel,
		String categoryCode,
		String provinceCode,
		String wardCode,
		Instant reportedFrom,
		Instant reportedTo,
		/** Set from JWT when {@code assignedToMe=true}; never from client-supplied officer id. */
		UUID primaryOfficerId,
		String searchText,
		boolean unitQueue,
		UnitQueuePhase queuePhase,
		/** Resolved server-side when {@code unitQueue=true}; never from client. */
		UUID queueUnitId,
		boolean unitQueueSort) {
}
