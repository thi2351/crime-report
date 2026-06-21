package com.crime_report.modules.evidence.business.command;

import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;

import java.util.UUID;

public record CancelEvidenceUploadResult(UUID evidenceId, EvidenceUploadStatus uploadStatus) {
}
