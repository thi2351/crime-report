package com.crime_report.modules.dispatch.domain;

import java.util.UUID;

public record EligibleDutyShift(UUID shiftId, UUID userId, UUID unitId, int openCaseCount) {
}
