package com.crime_report.modules.reportCase.lifecycle;

import java.util.UUID;

	public record AssignCaseCommand(UUID caseId, UUID assignedOfficerId, int version) {
}
