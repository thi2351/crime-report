package com.crime_report.modules.caselocking.business.command;

import java.util.UUID;

public record AcquireCaseLockCommand(UUID caseId, UUID officerId) {
}
