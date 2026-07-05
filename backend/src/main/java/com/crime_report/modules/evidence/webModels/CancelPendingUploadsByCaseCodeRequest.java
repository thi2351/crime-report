package com.crime_report.modules.evidence.webModels;

import java.util.List;

public record CancelPendingUploadsByCaseCodeRequest(List<String> friendlyEvidenceIds) {
}
