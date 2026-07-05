package com.crime_report.modules.evidence.business.command;

import java.util.List;
import java.util.UUID;

public record CancelPendingUploadsCommand(UUID caseId, List<String> friendlyEvidenceIds) {
}
