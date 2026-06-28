package com.crime_report.modules.reportCase.business.command;

import java.util.UUID;

public record AddCaseStaffCommand(UUID caseId, UUID userId, String assignmentRole) {
}
