package com.crime_report.modules.caselocking.business.command;

import java.util.UUID;

public record HeartbeatCaseLockCommand(UUID caseId, UUID officerId, String lockToken) {
}
