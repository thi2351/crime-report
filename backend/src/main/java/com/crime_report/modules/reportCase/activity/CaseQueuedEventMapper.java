package com.crime_report.modules.reportCase.activity;

import com.crime_report.modules.reportCase.activity.CaseActivityEventType;
import com.crime_report.modules.reportCase.activity.CaseEvent;
import com.crime_report.modules.reportCase.activity.CaseEventView;
import org.springframework.stereotype.Component;
import java.util.Map;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.baseView;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.detail;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.details;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.payload;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.stringValue;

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
