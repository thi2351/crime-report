package com.crime_report.modules.evidence.webModels;

import java.util.List;
import java.util.UUID;

public record CancelPendingUploadsByCaseCodeRequest(List<UUID> evidenceIds) {
}
