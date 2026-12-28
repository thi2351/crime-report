package com.crime_report.testsupport;

import com.crime_report.modules.reportCase.activity.CaseActivityActorKind;
import com.crime_report.modules.reportCase.activity.CaseActivityEventType;
import com.crime_report.modules.reportCase.activity.CaseActivityVisibility;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.activity.CaseActivityRecorder;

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
			UUID actorUserId,
			Instant reportedAt,
			Instant reviewAt) {
		recorder.recordCaseSubmitted(caseId, actorUserId, reportedAt);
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
