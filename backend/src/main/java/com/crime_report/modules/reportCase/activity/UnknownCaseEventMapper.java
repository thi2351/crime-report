package com.crime_report.modules.reportCase.activity;

import com.crime_report.modules.reportCase.activity.CaseEvent;
import com.crime_report.modules.reportCase.activity.CaseEventView;
import org.springframework.stereotype.Component;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.baseView;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.detail;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.details;

@Component
public class UnknownCaseEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return "UNKNOWN";
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		return baseView(
				event,
				"Sự kiện hồ sơ",
				event.summary(),
				"default",
				details(detail("Loại sự kiện", event.eventType().name())));
	}
}
