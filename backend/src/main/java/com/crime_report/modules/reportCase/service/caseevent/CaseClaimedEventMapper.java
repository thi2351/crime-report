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
public class CaseClaimedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.CASE_CLAIMED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String role = stringValue(payload, "role");
		String unit = stringValue(payload, "unitName");
		return baseView(
				event,
				"Nhận xử lý vụ việc",
				event.actorLabel() + " nhận xử lý vụ việc",
				"claim",
				details(
						detail("Vai trò", role),
						detail("Đơn vị", unit)));
	}
}
