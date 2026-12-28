package com.crime_report.modules.reportCase.activity;

import com.crime_report.modules.reportCase.activity.CaseActivityActorKind;
import com.crime_report.modules.reportCase.activity.CaseActivityEventType;
import com.crime_report.modules.reportCase.activity.CaseActivityVisibility;
import com.crime_report.modules.reportCase.activity.CaseEvent;
import com.crime_report.modules.reportCase.activity.CaseEventSeverity;
import com.crime_report.modules.reportCase.activity.CaseEventSource;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StatusChangedEventMapperTest {

	@Test
	void exposesRawStatusCodesSoTheUiNeedNotCompareLabels() {
		var event = new CaseEvent(
				UUID.randomUUID(),
				UUID.randomUUID(),
				CaseActivityEventType.STATUS_CHANGED,
				CaseActivityActorKind.OFFICER,
				null,
				null,
				null,
				"officer.demo",
				CaseEventSource.SYSTEM,
				CaseEventSeverity.INFO,
				"summary",
				"{\"fromStatus\":\"WAITING_FOR_TRANSFER\",\"toStatus\":\"TRANSFERRED_TO_INVESTIGATION\"}",
				null,
				null,
				CaseActivityVisibility.INTERNAL,
				true,
				Instant.now());

		var view = new StatusChangedEventMapper().toView(event);

		assertThat(view.fromStatus()).isEqualTo("WAITING_FOR_TRANSFER");
		assertThat(view.toStatus()).isEqualTo("TRANSFERRED_TO_INVESTIGATION");
	}
}
