package com.crime_report.modules.dispatch.domain;

import java.time.Instant;
import java.util.UUID;

public record ActiveDutyShift(UUID unitId, String unitName, String wardCode, Instant endsAt, String roleOnDuty) {
}
