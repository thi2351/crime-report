package com.crime_report.modules.reportCase.business.command;

import java.util.UUID;

public record RemoveCaseStaffCommand(UUID caseId, UUID userId) {
}
