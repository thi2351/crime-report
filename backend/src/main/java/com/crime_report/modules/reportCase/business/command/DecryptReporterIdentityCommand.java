package com.crime_report.modules.reportCase.business.command;

import java.util.UUID;

/**
 * Request to decrypt a case's reporter identity. {@code clientIp} is resolved at the controller and
 * recorded in the audit log (FR-19); {@code reason} is the actor-supplied justification.
 */
public record DecryptReporterIdentityCommand(UUID caseId, String reason, String clientIp) {
}
