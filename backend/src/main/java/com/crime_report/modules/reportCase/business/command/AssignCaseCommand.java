package com.crime_report.modules.reportCase.business.command;

import java.util.UUID;

public record AssignCaseCommand(UUID caseId, UUID handlingUnitId, int version, String lockToken) {
}
