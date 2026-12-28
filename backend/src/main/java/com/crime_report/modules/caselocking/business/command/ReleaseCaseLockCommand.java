package com.crime_report.modules.caselocking.business.command;

import java.util.UUID;

public record ReleaseCaseLockCommand(UUID caseId, String lockToken) {
}
