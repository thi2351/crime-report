package com.crime_report.modules.evidence.webmodels;

import java.util.List;

public record CancelPendingUploadsByCaseCodeRequest(List<String> friendlyEvidenceIds) {
}
