package com.crime_report.modules.evidence.docEntities.repository;

import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;

import java.util.Collection;
import java.util.UUID;

public interface EvidenceStatusCount {
	UUID getCaseId();

	EvidenceUploadStatus getUploadStatus();

	long getTotal();
}
