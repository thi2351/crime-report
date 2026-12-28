package com.crime_report.modules.caselocking.business.command;

import java.util.UUID;

public record HeartbeatCaseLockCommand(UUID caseId, String lockToken) {
}
