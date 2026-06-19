package com.crime_report.modules.caselocking.business.command;

import java.util.UUID;

public record AcquireCaseLockResult(boolean acquired, String lockToken, UUID lockedByOfficerId) {
}
