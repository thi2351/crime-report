package com.crime_report.testsupport;

import com.crime_report.modules.reportCase.domain.CaseActivityActorKind;
import com.crime_report.modules.reportCase.domain.CaseActivityEventType;
import com.crime_report.modules.reportCase.domain.CaseActivityVisibility;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;

import java.time.Instant;
import java.util.UUID;

public final class CaseActivityTestSupport {

	private CaseActivityTestSupport() {
	}

	public static void seedSubmitted(CaseActivityRecorder recorder, UUID caseId, Instant occurredAt) {
		recorder.recordStatusChanged(
				caseId,
				null,
				CaseActivityActorKind.CITIZEN,
				"Người báo tin",
				null,
				InternalCaseStatus.NEW,
				null,
				occurredAt);
	}

	public static void seedStatusChanged(
			CaseActivityRecorder recorder,
			UUID caseId,
			UUID actorUserId,
			String actorLabel,
			InternalCaseStatus from,
			InternalCaseStatus to,
			String reason,
			Instant occurredAt) {
		recorder.recordStatusChanged(
				caseId,
				actorUserId,
				CaseActivityActorKind.OFFICER,
				actorLabel,
				from,
				to,
				reason,
				occurredAt);
	}

	public static void seedPublicTimeline(
			CaseActivityRecorder recorder,
			UUID caseId,
			Instant reportedAt,
			Instant reviewAt) {
		recorder.recordCaseSubmitted(caseId, UUID.randomUUID(), reportedAt);
		recorder.recordStatusChanged(
				caseId,
				null,
				CaseActivityActorKind.OFFICER,
				"officer.demo",
				InternalCaseStatus.NEW,
				InternalCaseStatus.VERIFYING,
				null,
				reviewAt);
	}
}
