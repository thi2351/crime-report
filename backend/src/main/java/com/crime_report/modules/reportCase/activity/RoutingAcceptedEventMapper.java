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
public class RoutingAcceptedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.ROUTING_ACCEPTED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String routingType = stringValue(payload, "routingType");
		String fromUnit = stringValue(payload, "fromUnitName");
		String toUnit = stringValue(payload, "toUnitName");
		String officer = stringValue(payload, "targetOfficerUsername");
		String verb = routingVerb(routingType);
		String description = toUnit != null
				? event.actorLabel() + " chấp nhận " + verb + " → " + toUnit
				: event.actorLabel() + " chấp nhận " + verb;
		if (officer != null) {
			description += ", phân công " + officer;
		}
		return baseView(
				event,
				"Chấp nhận điều chỉnh phạm vi",
				description,
				"routing",
				details(
						detail("Loại", verb),
						detail("Từ đơn vị", fromUnit),
						detail("Đến đơn vị", toUnit),
						detail("Cán bộ được gán", officer)));
	}
}
