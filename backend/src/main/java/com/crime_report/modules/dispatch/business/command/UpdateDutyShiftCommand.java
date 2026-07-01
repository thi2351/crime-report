package com.crime_report.modules.dispatch.business.command;

import java.time.Instant;
import java.util.UUID;

public record UpdateDutyShiftCommand(UUID shiftId, Instant startsAt, Instant endsAt) {
}
