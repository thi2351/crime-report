package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@Profile("test")
class InMemoryCaseLockService implements CaseLockService {

	@Override
	public AcquireCaseLockResult tryAcquire(UUID caseId, UUID officerId) {
		return new AcquireCaseLockResult(true, "test-lock-token", officerId);
	}

	@Override
	public void heartbeat(UUID caseId, UUID officerId, String lockToken) {
	}

	@Override
	public void release(UUID caseId, UUID officerId, String lockToken) {
	}
}
