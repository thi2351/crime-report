package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;

import java.util.UUID;

public interface CaseLockService {

	AcquireCaseLockResult tryAcquire(UUID caseId, UUID officerId);

	void heartbeat(UUID caseId, UUID officerId, String lockToken);

	void release(UUID caseId, UUID officerId, String lockToken);
}
