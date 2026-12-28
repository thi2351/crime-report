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
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.routingVerb;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.stringValue;

@Component
public class RoutingRequestedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.ROUTING_REQUESTED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String routingType = stringValue(payload, "routingType");
		String fromUnit = stringValue(payload, "fromUnitName");
		String toUnit = stringValue(payload, "toUnitName");
		String reason = stringValue(payload, "reason");
		String verb = routingVerb(routingType);
		String description = fromUnit != null && toUnit != null
				? event.actorLabel() + " yêu cầu " + verb + " từ " + fromUnit + " → " + toUnit
				: event.actorLabel() + " yêu cầu " + verb;
		return baseView(
				event,
				"Yêu cầu điều chỉnh phạm vi",
				description,
				"routing",
				details(
						detail("Loại", verb),
						detail("Từ đơn vị", fromUnit),
						detail("Đến đơn vị", toUnit),
						detail("Lý do", reason)));
	}
}
