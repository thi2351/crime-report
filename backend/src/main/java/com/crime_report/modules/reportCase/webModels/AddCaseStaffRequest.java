package com.crime_report.modules.reportCase.webModels;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AddCaseStaffRequest(@NotNull UUID userId, String assignmentRole) {
}
