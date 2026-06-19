package com.crime_report.modules.reportCase.webModels;

import java.util.UUID;

public record AssignCaseRequest(UUID assignedUnitId, int version, String lockToken) {
}
