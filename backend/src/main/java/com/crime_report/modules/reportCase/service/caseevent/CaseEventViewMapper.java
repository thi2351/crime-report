package com.crime_report.modules.reportCase.service.caseevent;

import com.crime_report.modules.reportCase.domain.CaseEvent;
import com.crime_report.modules.reportCase.webModels.CaseEventView;

public interface CaseEventViewMapper {

	String supportedEventType();

	CaseEventView toView(CaseEvent event);
}
