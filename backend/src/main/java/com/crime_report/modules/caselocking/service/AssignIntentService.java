package com.crime_report.modules.caselocking.service;

import java.util.UUID;

public interface AssignIntentService {

	boolean tryAcquire(UUID caseId, UUID commanderId);

	void release(UUID caseId, UUID commanderId);
}
