package com.crime_report.modules.reportCase.webModels;

import java.util.UUID;

public record AssignCaseRequest(UUID handlingUnitId, int version, String lockToken) {
}
