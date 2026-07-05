package com.crime_report.modules.reportCase.service.caseevent;

import com.crime_report.modules.reportCase.domain.CaseEvent;
import com.crime_report.modules.reportCase.webModels.CaseEventView;
import org.springframework.stereotype.Component;

import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.baseView;
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.detail;
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.details;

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
