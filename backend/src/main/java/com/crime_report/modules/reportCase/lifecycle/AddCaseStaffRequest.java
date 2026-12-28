package com.crime_report.modules.reportCase.lifecycle;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AddCaseStaffRequest(@NotNull UUID userId, String assignmentRole) {
}
