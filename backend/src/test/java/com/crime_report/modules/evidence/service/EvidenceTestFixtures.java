package com.crime_report.modules.evidence.service;

import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseRow;

import java.time.Instant;
import java.util.UUID;

final class EvidenceTestFixtures {

	private EvidenceTestFixtures() {
	}

	static ReportCaseRow caseRow(UUID id, InternalCaseStatus status) {
		Instant now = Instant.parse("2026-01-01T00:00:00Z");
		return new ReportCaseRow(
				id,
				"RC-TEST-001",
				UUID.randomUUID(),
				"desc",
				now,
				now,
				status.name(),
				false,
				false,
				false,
				1,
				"MEDIUM",
				"Preliminary",
				null,
				"12",
				"7948",
				"addr",
				null,
				null,
				null,
				1,
				now);
	}

	static ReportCaseRow assignedCase(UUID id, InternalCaseStatus status, UUID unitId, UUID officerId) {
		Instant now = Instant.parse("2026-01-01T00:00:00Z");
		return new ReportCaseRow(
				id,
				"RC-TEST-002",
				UUID.randomUUID(),
				"desc",
				now,
				now,
				status.name(),
				false,
				false,
				false,
				1,
				"MEDIUM",
				"Preliminary",
				null,
				"12",
				"7948",
				"addr",
				unitId,
				officerId,
				unitId,
				1,
				now);
	}
}
