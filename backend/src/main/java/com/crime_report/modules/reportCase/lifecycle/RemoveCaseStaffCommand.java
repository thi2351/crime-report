package com.crime_report.modules.reportCase.lifecycle;

import java.util.UUID;

public record RemoveCaseStaffCommand(UUID caseId, UUID userId) {
}
