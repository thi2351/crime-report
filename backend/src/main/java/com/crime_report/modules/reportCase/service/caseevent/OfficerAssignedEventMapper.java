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
public class OfficerAssignedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.OFFICER_ASSIGNED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String officer = stringValue(payload, "targetOfficerUsername");
		if (officer == null) {
			officer = stringValue(payload, "officerUsername");
		}
		String unit = stringValue(payload, "toUnitName");
		if (unit == null) {
			unit = stringValue(payload, "unitName");
		}
		String dispatchReason = stringValue(payload, "dispatchReason");
		String description = officer != null
				? "Phân công cho " + officer + (unit != null ? " tại " + unit : "")
				: "Phân công cán bộ xử lý hồ sơ";
		return baseView(
				event,
				"Phân công",
				description,
				"assignment",
				details(
						detail("Cán bộ", officer),
						detail("Đơn vị", unit),
						detail("Lý do phân công", dispatchReason)));
	}
}
