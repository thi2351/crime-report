package com.crime_report.modules.reportCase.activity;

import com.crime_report.modules.reportCase.activity.CaseEvent;
import com.crime_report.modules.reportCase.activity.CaseEventView;

public interface CaseEventViewMapper {

	String supportedEventType();

	CaseEventView toView(CaseEvent event);
}
