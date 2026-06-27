package com.crime_report.modules.reportCase.service.caseevent;

import com.crime_report.modules.reportCase.domain.CaseActivityEventType;
import com.crime_report.modules.reportCase.domain.CaseEvent;
import com.crime_report.modules.reportCase.webModels.CaseEventView;
import org.springframework.stereotype.Component;

import java.util.Map;

import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.baseView;
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.detail;
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.details;
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.payload;
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.stringValue;

@Component
public class CaseQueuedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.CASE_QUEUED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String unit = stringValue(payload, "targetUnitName");
		String queueReason = stringValue(payload, "queueReason");
		String description = unit != null
				? "Vụ việc vào hàng đợi đơn vị " + unit
				: "Vụ việc vào hàng đợi đơn vị";
		return baseView(
				event,
				"Vào hàng đợi",
				description,
				"queue",
				details(
						detail("Đơn vị", unit),
						detail("Lý do", queueReason)));
	}
}
