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
public class InvestigationHandoffEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.INVESTIGATION_HANDOFF.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String toUnit = stringValue(payload, "toUnitName");
		String officer = stringValue(payload, "targetOfficerUsername");
		String reason = stringValue(payload, "reason");
		String description = event.actorLabel() + " chuyển sang điều tra";
		if (toUnit != null) {
			description += " → " + toUnit;
		}
		if (officer != null) {
			description += ", phân công " + officer;
		}
		return baseView(
				event,
				"Chuyển sang điều tra",
				description,
				"transfer",
				details(
						detail("Đơn vị điều tra", toUnit),
						detail("Cán bộ được gán", officer),
						detail("Lý do", reason)));
	}
}
