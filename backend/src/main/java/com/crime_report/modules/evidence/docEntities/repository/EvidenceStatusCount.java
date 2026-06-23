package com.crime_report.modules.evidence.docEntities.repository;

import java.util.UUID;

import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;

public interface EvidenceStatusCount {
	UUID getCaseId();

	EvidenceUploadStatus getUploadStatus();

	long getTotal();
}
