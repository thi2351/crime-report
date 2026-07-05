package com.crime_report.modules.reportCase.webModels;

import java.time.Instant;
import java.util.UUID;

public record CaseStaffMemberResponse(
		UUID userId,
		String username,
		String assignmentRole,
		UUID addedByUserId,
		String addedByUsername,
		Instant assignedAt) {
}
