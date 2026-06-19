package com.crime_report.modules.reportCase.webModels;

import com.crime_report.modules.reportCase.domain.InternalCaseStatus;

public record ChangeCaseStatusRequest(InternalCaseStatus toStatus, String reason, int version, String lockToken) {
}
