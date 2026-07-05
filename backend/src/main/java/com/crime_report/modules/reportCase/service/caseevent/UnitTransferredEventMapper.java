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
public class UnitTransferredEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.UNIT_TRANSFERRED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String fromUnit = stringValue(payload, "fromUnitName");
		String toUnit = stringValue(payload, "toUnitName");
		String receivingUnit = stringValue(payload, "receivingUnitName");
		String reason = stringValue(payload, "reason");
		String description = toUnit != null
				? event.actorLabel() + " chuyển vụ việc → " + toUnit
				: event.actorLabel() + " chuyển vụ việc";
		return baseView(
				event,
				"Chuyển đơn vị tiếp nhận",
				description,
				"transfer",
				details(
						detail("Từ đơn vị", fromUnit),
						detail("Đến đơn vị", toUnit),
						detail("Đơn vị tiếp nhận", receivingUnit),
						detail("Lý do", reason)));
	}
}
