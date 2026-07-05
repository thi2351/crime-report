package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;

public record CancelEvidenceUploadResult(String friendlyEvidenceId, EvidenceUploadStatus uploadStatus) {
}
