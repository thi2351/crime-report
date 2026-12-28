package com.crime_report.modules.reportCase.lifecycle;

import java.util.UUID;

public record AddCaseStaffCommand(UUID caseId, UUID userId, String assignmentRole) {
}
