package com.crime_report.modules.caselocking.business.command;

import java.util.UUID;

/** {@code officerId} is supplied by the client; only a matching {@code lockToken} releases the lock. */
public record ReleaseCaseLockBeaconCommand(UUID caseId, UUID officerId, String lockToken) {
}
