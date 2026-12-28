package com.crime_report.modules.reportCase.activity;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.crime_report.modules.reportCase.activity.CaseActivityActorKind;
import com.crime_report.modules.reportCase.activity.CaseActivityEventType;
import com.crime_report.modules.reportCase.activity.CaseActivityVisibility;
import com.crime_report.modules.reportCase.activity.CaseEvent;
import com.crime_report.modules.reportCase.activity.CaseEventSeverity;
import com.crime_report.modules.reportCase.activity.CaseEventSource;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class LiveNotificationBroadcasterTest {

	@Mock
	private LiveNotificationRegistry registry;

	@InjectMocks
	private LiveNotificationBroadcaster broadcaster;

	@Test
	void sendsVisibleEventToItsJurisdiction() {
		broadcaster.broadcast(event(true), "12", "7948", "{}");

		verify(registry).broadcast("12", "7948", "{}");
	}

	@Test
	void neverSendsEventHiddenFromCaseTeam() {
		broadcaster.broadcast(event(false), "12", "7948", "{}");

		verifyNoInteractions(registry);
	}

	@Test
	void dropsEventWithoutProvinceInsteadOfSendingToEveryone() {
		broadcaster.broadcast(event(true), null, null, "{}");

		verifyNoInteractions(registry);
	}

	private static CaseEvent event(boolean visibleToCaseTeam) {
		return new CaseEvent(
				UUID.randomUUID(),
				UUID.randomUUID(),
				CaseActivityEventType.STATUS_CHANGED,
				CaseActivityActorKind.OFFICER,
				null,
				null,
				null,
				"Officer",
				CaseEventSource.SYSTEM,
				CaseEventSeverity.INFO,
				"summary",
				"{}",
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				visibleToCaseTeam,
				Instant.now());
	}
}
